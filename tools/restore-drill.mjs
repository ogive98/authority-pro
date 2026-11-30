import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { createHash, randomUUID } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { accessLocalEnvironment } from './local-environment.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const directory = join(root, 'tmp/restore-drill');
const migrations = join(root, 'backend', 'src', 'main', 'resources', 'db', 'migration');
const container = 'authority-pro-postgres';
const admin = 'authority_pro_operator';
const databaseOwner = 'authority_pro_owner';
const versions = ['V1', 'V2', 'V3', 'V4', 'V5'];
const maxDump = 64 * 1024 * 1024;
const sha = value => createHash('sha256').update(value).digest('hex');

export const SOURCE = 'authority_pro';
export const TARGET = 'authority_pro_restore_drill';

export function validateCommand(args) {
  assert.ok(Array.isArray(args) && args.length === 1 && args[0] === 'execute',
    'The drill runs only as: node tools/restore-drill.mjs execute');
  return 'execute';
}

export function validateNames(source, target) {
  assert.equal(source, SOURCE, 'Unexpected drill source');
  assert.equal(target, TARGET, 'Unexpected drill target');
  return { source, target };
}

export function dumpHeaderValid(buffer) {
  return Buffer.isBuffer(buffer) && buffer.length > 5 && buffer.length <= maxDump
    && buffer.subarray(0, 5).toString('ascii') === 'PGDMP';
}

export function migrationDigests(entries) {
  assert.ok(Array.isArray(entries) && entries.length === versions.length);
  const digests = {};
  for (const { name, content } of entries) {
    const match = /^(V\d+)__[a-z0-9_]+\.sql$/i.exec(name);
    assert.ok(match && versions.includes(match[1].toUpperCase()), `Unexpected migration file ${name}`);
    const version = match[1].toUpperCase();
    assert.ok(!Object.hasOwn(digests, version), `Duplicate migration version ${version}`);
    digests[version] = { file: name, sha256: sha(content) };
  }
  assert.deepEqual(Object.keys(digests).sort(), [...versions].sort());
  return digests;
}

export function fingerprintDigest(lines) {
  assert.ok(Array.isArray(lines));
  return sha(lines.join('\n'));
}

export const catalogSql = `SET statement_timeout = '120s'; SET lock_timeout = '2s';
SELECT kind || '|' || name || '|' || detail FROM (
  SELECT 'schema' AS kind, n.nspname AS name,
    pg_get_userbyid(n.nspowner) || '|' || COALESCE(n.nspacl::text, '') AS detail
    FROM pg_namespace n WHERE n.nspname IN ('tenancy', 'audit', 'identity', 'access')
  UNION ALL
  SELECT 'relation', n.nspname || '.' || c.relname,
    c.relkind::text || '|' || pg_get_userbyid(c.relowner) || '|' || c.relrowsecurity::text
      || c.relforcerowsecurity::text || '|' || COALESCE(c.relacl::text, '')
    FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
    WHERE c.relkind IN ('r', 'S', 'p')
      AND n.nspname IN ('tenancy', 'audit', 'identity', 'access', 'public')
  UNION ALL
  SELECT 'policy', p.schemaname || '.' || p.tablename || '.' || p.policyname,
    p.cmd || '|' || COALESCE(p.qual, '') || '|' || COALESCE(p.with_check, '') || '|' || p.roles::text
    FROM pg_policies p WHERE p.schemaname IN ('tenancy', 'audit', 'identity', 'access', 'public')
  UNION ALL
  SELECT 'rowcount', n.nspname || '.' || c.relname,
    (xpath('/row/c/text()', query_to_xml(format('SELECT count(*) AS c FROM %I.%I', n.nspname, c.relname), false, true, '')))[1]::text
    FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
    WHERE c.relkind = 'r' AND n.nspname IN ('tenancy', 'audit', 'identity', 'access', 'public')
) AS fingerprint ORDER BY kind, name;`;

export const flywaySql = `SET statement_timeout = '30s';
SELECT installed_rank || '|' || COALESCE(version, '') || '|' || script || '|' || success::text
FROM public.flyway_schema_history ORDER BY installed_rank;`;

function environment() {
  const env = { ...process.env };
  for (const key of Object.keys(env)) {
    if (/^(AUTHORITY_PRO_|SPRING_|SERVER_|MANAGEMENT_|PG|FLYWAY_|JDBC_|HIKARI_|DATABASE_|DB_|COMPOSE_)/i.test(key)) {
      delete env[key];
    }
  }
  return env;
}

function docker(args, input, timeout = 120000) {
  const result = spawnSync('docker', args, { cwd: root, env: environment(), input, windowsHide: true,
    timeout, maxBuffer: maxDump + 1024 * 1024 });
  if (result.error || result.status !== 0) throw new Error(`Docker ${args[0]} failed; raw output withheld`);
  return result.stdout;
}

function inspect(format) {
  return docker(['inspect', '--format', format, container]).toString('utf8').trim();
}

async function ensureRunning(environmentId) {
  assert.equal(inspect('{{index .Config.Labels "com.authoritypro.environment"}}'), environmentId,
    'The container is not bound to the verified Authority Pro environment');
  if (inspect('{{.State.Running}}') === 'true') return false;
  docker(['start', container]);
  const deadline = Date.now() + 90000;
  while (Date.now() < deadline) {
    const state = JSON.parse(inspect('{{json .State}}'));
    if (!state.Running || state.Health?.Status === 'unhealthy') {
      throw new Error('Dedicated PostgreSQL failed startup; retained resources require inspection');
    }
    if (state.Health?.Status === 'healthy') return true;
    await delay(500);
  }
  throw new Error('Dedicated PostgreSQL startup timed out; retained resources require inspection');
}

const shellScript = 'unset PGPASSWORD PGSERVICE PGSERVICEFILE PGHOSTADDR; IFS= read -r PGPASSWORD; '
  + 'export PGPASSWORD; exec "$@"';

function psql(passwords, database, text, timeout = 30000) {
  assert.ok([SOURCE, TARGET, 'postgres'].includes(database), 'Unknown project database');
  const input = Buffer.concat([Buffer.from(`${passwords[admin]}\n`), Buffer.from(text)]);
  try {
    return docker(['exec', '-i', '--env', 'PGPASSFILE=/nonexistent-authority-pro-password-file',
      container, 'sh', '-c', shellScript, 'sh', 'psql', '--no-psqlrc', '--no-password',
      '--host=127.0.0.1', '--port=5432', `--username=${admin}`, `--dbname=${database}`,
      '--set=ON_ERROR_STOP=1', '--set=VERBOSITY=sqlstate', '--quiet', '--tuples-only', '--no-align'], input, timeout)
      .toString('utf8').trim();
  } finally {
    input.fill(0);
  }
}

function dump(passwords) {
  const input = Buffer.from(`${passwords[admin]}\n`);
  try {
    return docker(['exec', '-i', '--env', 'PGPASSFILE=/nonexistent-authority-pro-password-file',
      container, 'sh', '-c', shellScript, 'sh', 'pg_dump', '--no-password', '--host=127.0.0.1',
      '--port=5432', `--username=${admin}`, `--dbname=${SOURCE}`, '--format=custom'], input);
  } finally {
    input.fill(0);
  }
}

function restore(passwords, body) {
  const input = Buffer.concat([Buffer.from(`${passwords[admin]}\n`), body]);
  try {
    docker(['exec', '-i', '--env', 'PGPASSFILE=/nonexistent-authority-pro-password-file',
      container, 'sh', '-c', shellScript, 'sh', 'pg_restore', '--no-password', '--host=127.0.0.1',
      '--port=5432', `--username=${admin}`, `--dbname=${TARGET}`,
      '--single-transaction', '--exit-on-error'], input);
  } finally {
    input.fill(0);
  }
}

function readMigrations() {
  const names = readdirSync(migrations).sort();
  return versions.map(version => {
    const matches = names.filter(name => name.startsWith(`${version}__`) && /^[a-z0-9_]+\.sql$/i.test(name));
    assert.equal(matches.length, 1, `Expected exactly one ${version} migration`);
    return { name: matches[0], content: readFileSync(join(migrations, matches[0])) };
  });
}

function writeEvidence(record) {
  mkdirSync(directory, { recursive: true });
  const file = join(directory, `${record.id}.json`);
  writeFileSync(file, `${JSON.stringify(record, null, 2)}\n`, 'utf8');
  return file;
}

async function execute() {
  validateCommand(process.argv.slice(2));
  validateNames(SOURCE, TARGET);
  const { state, passwords } = accessLocalEnvironment();
  const record = {
    version: 1,
    id: randomUUID(),
    at: new Date().toISOString(),
    source: SOURCE,
    target: TARGET,
    result: 'failed',
    phase: 'preflight',
    startedByTool: false,
    scope: 'single-cluster V1 backup and restore; not disaster recovery, PITR, performance baseline or RPO/RTO acceptance',
  };
  let created = false;
  let started = false;
  let primary;
  const startedAt = Date.now();
  try {
    started = await ensureRunning(state.id);
    record.startedByTool = started;
    record.phase = 'inspect';
    const exists = psql(passwords, 'postgres', `SELECT count(*) FROM pg_database WHERE datname = '${TARGET}';`);
    assert.equal(exists, '0', `${TARGET} already exists; inspect it before any new drill`);
    record.migrations = migrationDigests(readMigrations());
    const sourceCatalog = psql(passwords, SOURCE, catalogSql).split('\n');
    const sourceFlyway = psql(passwords, SOURCE, flywaySql).split('\n').filter(Boolean);
    assert.equal(sourceFlyway.length, 1, 'The source must record exactly one applied migration');
    const [rank, version, script, success] = sourceFlyway[0].split('|');
    assert.deepEqual([rank, version, success], ['1', '1', 'true'], 'The source migration history is not V1 success');
    assert.match(script, /^V1__/, 'The source migration history is not V1');
    record.phase = 'dump';
    let mark = Date.now();
    const body = dump(passwords);
    record.dump = { bytes: body.length, sha256: sha(body) };
    record.durationsMs = { dump: Date.now() - mark };
    assert.ok(dumpHeaderValid(body), 'The dump is not a bounded PostgreSQL custom archive');
    record.phase = 'create';
    psql(passwords, 'postgres', `CREATE DATABASE ${TARGET} WITH OWNER ${databaseOwner} TEMPLATE template0;`, 60000);
    created = true;
    record.phase = 'restore';
    mark = Date.now();
    restore(passwords, body);
    record.durationsMs.restore = Date.now() - mark;
    body.fill(0);
    record.phase = 'verify';
    const targetCatalog = psql(passwords, TARGET, catalogSql).split('\n');
    const targetFlyway = psql(passwords, TARGET, flywaySql).split('\n').filter(Boolean);
    assert.deepEqual(targetCatalog, sourceCatalog, 'The restored catalog differs from the source');
    assert.deepEqual(targetFlyway, sourceFlyway, 'The restored Flyway history differs from the source');
    record.fingerprint = { sha256: fingerprintDigest(sourceCatalog), entries: sourceCatalog.length };
    record.flyway = { rows: sourceFlyway.length, equal: true };
    record.result = 'passed';
    record.phase = 'done';
  } catch (error) {
    primary = error;
  } finally {
    const cleanup = [];
    if (created) {
      try {
        psql(passwords, 'postgres', `DROP DATABASE IF EXISTS ${TARGET} WITH (FORCE);`, 60000);
      } catch {
        cleanup.push('target database retained');
      }
    }
    if (started) {
      try {
        docker(['stop', container], undefined, 60000);
      } catch {
        cleanup.push('container retained running');
      }
    }
    record.durationsMs = { ...record.durationsMs, total: Date.now() - startedAt };
    if (cleanup.length) {
      record.cleanup = cleanup;
      record.result = 'failed';
      if (record.phase === 'done') record.phase = 'cleanup';
    }
    const file = writeEvidence(record);
    if (primary || cleanup.length) {
      process.stderr.write(`RESTORE_DRILL_FAILED phase=${record.phase} evidence=${file}\n`);
      if (primary) process.stderr.write(`${String(primary.message).slice(0, 300)}\n`);
      process.exitCode = 1;
    } else {
      process.stdout.write(`RESTORE_DRILL_OK evidence=${file} dumpBytes=${record.dump.bytes} `
        + `fingerprint=${record.fingerprint.sha256}\n`);
    }
  }
}

const invokedDirectly = process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href;

if (invokedDirectly) {
  if (!existsSync(join(root, 'tmp', 'l03', 'environment.json'))) {
    process.stderr.write('A verified local environment is required; run environment:prepare and environment:verify first.\n');
    process.exitCode = 1;
  } else {
    try {
      await execute();
    } catch (error) {
      process.stderr.write(`RESTORE_DRILL_REFUSED ${String(error.message).slice(0, 200)}\n`);
      process.exitCode = 2;
    }
  }
}
