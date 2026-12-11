import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { accessLocalEnvironment } from './local-environment.mjs';
import { ELIGIBLE_DATABASES } from './audit-retention.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const evidenceDirectory = join(root, 'tmp', 'h08-writer');
const container = 'authority-pro-postgres';
const role = 'authority_pro_migrator';
const activationKey = 'AUTHORITY_PRO_H08_WRITER';
const activationValue = 'execute';
const INSTANT = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const ACTOR = '00000000-0000-0000-0000-000000000000';
export const ACTION_CODE = 'qualification.h08.writer';
export const MAX_ROWS = 1000;
export const BATCH_ROWS = 30;

export function parseArguments(args, now = new Date()) {
  assert.ok(Array.isArray(args), 'Arguments must be an array');
  const [command, ...rest] = args;
  assert.equal(command, 'write', 'H08_WRITER_REFUSED choose write');
  const parsed = { command, execute: false, count: 300 };
  for (let index = 0; index < rest.length; index++) {
    const flag = rest[index];
    if (flag === '--database') {
      assert.equal(parsed.database, undefined, '--database is given once');
      assert.ok(rest[index + 1] !== undefined, '--database requires a value');
      parsed.database = rest[++index];
    } else if (flag === '--run') {
      assert.equal(parsed.run, undefined, '--run is given once');
      assert.ok(rest[index + 1] !== undefined, '--run requires a value');
      parsed.run = rest[++index];
    } else if (flag === '--count') {
      assert.equal(parsed.explicitCount, undefined, '--count is given once');
      assert.ok(rest[index + 1] !== undefined, '--count requires a value');
      parsed.explicitCount = rest[++index];
    } else if (flag === '--at') {
      assert.equal(parsed.at, undefined, '--at is given once');
      assert.ok(rest[index + 1] !== undefined, '--at requires a value');
      parsed.at = rest[++index];
    } else if (flag === '--execute') {
      assert.equal(parsed.execute, false, '--execute is given once');
      parsed.execute = true;
    } else {
      throw new Error(`Unexpected writer argument ${String(flag).slice(0, 40)}`);
    }
  }
  assert.ok(typeof parsed.database === 'string', 'Choose --database with an eligible qualification database');
  assert.ok(ELIGIBLE_DATABASES.includes(parsed.database),
    `H08_WRITER_REFUSED ${parsed.database} is not an eligible qualification database`);
  if (parsed.explicitCount !== undefined) {
    assert.match(parsed.explicitCount, /^[1-9][0-9]{0,3}$/, 'H08_WRITER_REFUSED --count is 1..1000');
    parsed.count = Number(parsed.explicitCount);
    assert.ok(parsed.count <= MAX_ROWS, 'H08_WRITER_REFUSED --count is 1..1000');
  }
  delete parsed.explicitCount;
  parsed.run ??= randomUUID();
  assert.match(parsed.run, UUID, 'H08_WRITER_REFUSED --run must be a lowercase UUID');
  if (parsed.at !== undefined) {
    assert.match(parsed.at, INSTANT, 'H08_WRITER_REFUSED --at must be a millisecond UTC instant');
    assert.ok(Date.parse(parsed.at) <= now.getTime(), 'H08_WRITER_REFUSED --at must not be in the future');
  }
  return parsed;
}

export function requireActivation(execute, environment = process.env) {
  if (!execute) return false;
  assert.ok(environment[activationKey] === activationValue,
    `H08_WRITER_DISABLED set ${activationKey}=${activationValue} to activate; no row was written`);
  return true;
}

export function writerStatement(database, run, from, to, at) {
  assert.ok(ELIGIBLE_DATABASES.includes(database), 'H08_WRITER_REFUSED unknown database');
  assert.match(run, UUID, 'H08_WRITER_REFUSED invalid run identifier');
  assert.ok(Number.isInteger(from) && Number.isInteger(to) && from >= 1 && to >= from && to <= MAX_ROWS,
    'H08_WRITER_REFUSED invalid batch bounds');
  assert.ok(at === undefined || INSTANT.test(at), 'H08_WRITER_REFUSED invalid instant');
  const occurred = at === undefined ? '' : `, occurred_at`;
  const occurredValue = at === undefined ? '' : `, '${at}'::timestamptz`;
  return 'INSERT INTO audit.control_plane_records (record_id, action_code, action_version, '
    + 'actor_id, actor_kind, target_type, target_id, schema_version, metadata'
    + `${occurred}) SELECT gen_random_uuid(), '${ACTION_CODE}', 1, '${ACTOR}', 'service', `
    + `'qualification', 'h08-${run}-' || g, 1, '{}'::jsonb${occurredValue} `
    + `FROM generate_series(${from}, ${to}) AS g;`;
}

function environment() {
  const result = { ...process.env };
  for (const key of ['PGPASSWORD', 'PGSERVICE', 'PGSERVICEFILE', 'PSQLRC', 'PGOPTIONS']) delete result[key];
  return result;
}

const shellScript = 'unset PGPASSWORD PGSERVICE PGSERVICEFILE PGHOSTADDR; IFS= read -r PGPASSWORD; '
  + 'export PGPASSWORD; exec "$@"';

function psql(password, database, text, timeout = 60000) {
  assert.ok(ELIGIBLE_DATABASES.includes(database), 'Unknown project database');
  const input = Buffer.concat([Buffer.from(`${password}\n`), Buffer.from(text)]);
  try {
    const result = spawnSync('docker', ['exec', '-i', '--env', 'PGPASSFILE=/nonexistent-authority-pro-password-file',
      container, 'sh', '-c', shellScript, 'sh', 'psql', '--no-psqlrc', '--no-password',
      '--host=127.0.0.1', '--port=5432', `--username=${role}`, `--dbname=${database}`,
      '--set=ON_ERROR_STOP=1', '--set=VERBOSITY=sqlstate', '--quiet', '--tuples-only', '--no-align'],
    { cwd: root, env: environment(), input, windowsHide: true, timeout, maxBuffer: 8 * 1024 * 1024 });
    if (result.error || result.status !== 0) throw new Error('H08_WRITER_SQL_FAILED raw output withheld');
    return result.stdout.toString('utf8').trim();
  } finally {
    input.fill(0);
  }
}

const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));

async function main(args) {
  const parsed = parseArguments(args);
  const active = requireActivation(parsed.execute);
  if (!active) {
    console.log(`H08_WRITER_DRY_RUN database=${parsed.database} run=${parsed.run} rows=${parsed.count}`);
    return { executed: false };
  }
  const { passwords } = accessLocalEnvironment();
  const password = passwords[role];
  assert.ok(typeof password === 'string' && password.length >= 32, 'The migrator password is missing from the store');
  const startedAt = new Date();
  const mark = Date.now();
  let batches = 0;
  for (let from = 1; from <= parsed.count; from += BATCH_ROWS) {
    const to = Math.min(from + BATCH_ROWS - 1, parsed.count);
    psql(password, parsed.database, writerStatement(parsed.database, parsed.run, from, to, parsed.at));
    batches += 1;
    if (to < parsed.count) await sleep(200);
  }
  const finishedAt = new Date();
  mkdirSync(evidenceDirectory, { recursive: true, mode: 0o700 });
  const evidence = {
    version: 1, runId: parsed.run, database: parsed.database, count: parsed.count, batches,
    at: parsed.at ?? null, executed: true,
    startedAt: startedAt.toISOString(), finishedAt: finishedAt.toISOString(),
    durationMs: Date.now() - mark,
  };
  writeFileSync(join(evidenceDirectory, `run-${parsed.run}.json`),
    `${JSON.stringify(evidence, null, 2)}\n`, { flag: 'wx', mode: 0o600 });
  console.log(`H08_WRITER_OK database=${parsed.database} run=${parsed.run} rows=${parsed.count}`);
  console.log(`H08_WRITER_EVIDENCE tmp/h08-writer/run-${parsed.run}.json`);
  return evidence;
}

if (process.argv[1] && pathToFileURL(process.argv[1]).href === import.meta.url) {
  main(process.argv.slice(2)).catch(error => {
    console.error(error instanceof assert.AssertionError || /^H08_WRITER_/.test(error.message)
      ? error.message : 'H08_WRITER_REFUSED no row was written');
    process.exitCode = 2;
  });
}
