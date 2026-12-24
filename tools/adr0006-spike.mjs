import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { freemem } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import pg from 'pg';
import { accessLocalEnvironment, protectedContainerSnapshot } from './local-environment.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const directory = join(root, 'tmp/ld-spike');
const backendDirectory = join(root, 'backend');
const jdk = join(root, 'tmp/l02/tooling/jdk-21.0.13+9');
const databaseName = 'authority_pro_ld_spike';
const mainDatabase = 'authority_pro';
const admin = 'authority_pro_operator';
const owner = 'authority_pro_owner';
const migrator = 'authority_pro_migrator';
const runtime = 'authority_pro_runtime';
const markerPattern = /^ld-spike-[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const evidencePattern = /^SPIKE_EVIDENCE option=([12]) row=(\d+) verdict=(PASS|FAIL) detail=(.*)$/;
const versionPattern = /^SPIKE_VERSION key=([a-z0-9-]+) value=(.*)$/;
export const EXPECTED_ROWS = 12;
export const EXPECTED_OPTIONS = [1, 2];
export const MINIMUM_MEMORY = 640 * 1024 * 1024;

export function validateDatabaseName(name) {
  if (name !== databaseName) throw new Error('DATABASE_SELECTION_INVALID only authority_pro_ld_spike may be selected');
  return name;
}

export function guardMemory(bytes, minimum = MINIMUM_MEMORY) {
  if (!Number.isFinite(bytes) || bytes < minimum) {
    throw new Error(`MEMORY_GUARD_REFUSED free memory below ${Math.round(minimum / 1048576)} MiB`);
  }
  return bytes;
}

export function classifyTarget(rows) {
  assert.ok(Array.isArray(rows));
  if (rows.length === 0) return 'absent';
  if (rows.length !== 1) throw new Error('DATABASE_MARKER_INVALID duplicate catalog rows');
  const [row] = rows;
  if (row.db_owner !== owner || !markerPattern.test(row.marker ?? '')) {
    throw new Error('DATABASE_MARKER_INVALID the existing database is not a spike-owned disposable database');
  }
  return 'disposable';
}

export function redactSecrets(text) {
  return String(text).replace(/[A-Za-z0-9_-]{32,256}/g, token =>
    token.startsWith('authority_pro_') || /^[A-Z][A-Z0-9_]*$/.test(token) ? token : '<redacted>');
}

export function parseQualificationOutput(text) {
  const versions = {};
  const rows = [];
  for (const raw of String(text).split(/\r?\n/)) {
    const line = raw.trim();
    const version = line.match(versionPattern);
    if (version) {
      versions[version[1]] = version[2].trim();
      continue;
    }
    const evidence = line.match(evidencePattern);
    if (evidence) {
      rows.push({ option: Number(evidence[1]), row: Number(evidence[2]), verdict: evidence[3], detail: evidence[4] });
    }
  }
  return { versions, rows };
}

export function validateEvidence(evidence) {
  assert.ok(evidence && Array.isArray(evidence.rows), 'SPIKE_EVIDENCE_MISSING no evidence lines were captured');
  const seen = new Set();
  for (const entry of evidence.rows) {
    if (!EXPECTED_OPTIONS.includes(entry.option) || entry.row < 1 || entry.row > EXPECTED_ROWS
      || !['PASS', 'FAIL'].includes(entry.verdict) || typeof entry.detail !== 'string' || entry.detail.trim() === '') {
      throw new Error('SPIKE_EVIDENCE_INVALID malformed evidence row');
    }
    const key = `${entry.option}:${entry.row}`;
    if (seen.has(key)) throw new Error(`SPIKE_EVIDENCE_INVALID duplicate row ${key}`);
    seen.add(key);
  }
  const missing = [];
  for (const option of EXPECTED_OPTIONS) {
    for (let row = 1; row <= EXPECTED_ROWS; row += 1) {
      if (!seen.has(`${option}:${row}`)) missing.push(`${option}:${row}`);
    }
  }
  if (missing.length) throw new Error(`SPIKE_EVIDENCE_INCOMPLETE missing rows ${missing.join(', ')}`);
  const versions = evidence.versions ?? {};
  for (const key of ['postgresql', 'spring-boot', 'spring-modulith-events', 'spring-jdbc', 'flyway', 'java']) {
    if (typeof versions[key] !== 'string' || versions[key].trim() === '') {
      throw new Error(`SPIKE_VERSION_MISSING ${key}`);
    }
  }
  if (versions.postgresql !== '16.16') throw new Error('SPIKE_VERSION_UNEXPECTED PostgreSQL must be 16.16');
  if (versions['spring-modulith-events'] !== '2.1.3') throw new Error('SPIKE_VERSION_UNEXPECTED Spring Modulith must be 2.1.3');
  if (versions['spring-boot'] !== '4.1.4') throw new Error('SPIKE_VERSION_UNEXPECTED Spring Boot must be 4.1.4');
  const matrix = {};
  for (const option of EXPECTED_OPTIONS) {
    matrix[option] = evidence.rows
      .filter(entry => entry.option === option)
      .sort((left, right) => left.row - right.row)
      .map(entry => ({ row: entry.row, verdict: entry.verdict, detail: entry.detail }));
  }
  return { versions: { ...versions }, matrix };
}

function client(passwords, database, role = admin, write = false) {
  return new pg.Client({
    host: '127.0.0.1', port: 5434, user: role, password: passwords[role], database, ssl: false,
    application_name: 'authority-pro-ld-spike-guard', connectionTimeoutMillis: 5000, query_timeout: 15000,
    options: `-c statement_timeout=15000 -c lock_timeout=3000 -c search_path=pg_catalog -c row_security=on${write ? '' : ' -c default_transaction_read_only=on'}`,
  });
}

async function query(passwords, database, text, values = [], write = false, role = admin) {
  const connection = client(passwords, database, role, write);
  try {
    await connection.connect();
    return (await connection.query(text, values)).rows;
  } catch (error) {
    throw new Error(`DATABASE_QUERY_FAILED ${String(error && error.code ? error.code : 'unknown')}`);
  } finally {
    await connection.end();
  }
}

async function fingerprint(passwords) {
  return (await query(passwords, mainDatabase, `
    SELECT md5(string_agg(value, '|' ORDER BY value)) AS fingerprint FROM (
      SELECT n.nspname || '.' || c.relname || ':' || c.relkind::text || ':' || c.relrowsecurity::text
        || ':' || c.relforcerowsecurity::text AS value
      FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
      WHERE n.nspname !~ '^pg_' AND n.nspname <> 'information_schema'
      UNION ALL
      SELECT 'history:' || version || ':' || script || ':' || checksum FROM public.flyway_schema_history
      UNION ALL
      SELECT 'rows:' || (SELECT count(*) FROM tenancy.tenants) || ':' || (SELECT count(*) FROM tenancy.companies)
        || ':' || (SELECT count(*) FROM tenancy.sites) || ':' || (SELECT count(*) FROM tenancy.memberships)
    ) catalog`))[0].fingerprint;
}

async function identities(passwords) {
  return query(passwords, 'postgres',
    "SELECT datname, pg_get_userbyid(datdba) AS db_owner, shobj_description(oid, 'pg_database') AS marker, "
    + 'datallowconn, datconnlimit, datacl::text FROM pg_database ORDER BY datname');
}

async function targetRows(passwords) {
  return query(passwords, 'postgres',
    "SELECT datname, pg_get_userbyid(datdba) AS db_owner, shobj_description(oid, 'pg_database') AS marker "
    + 'FROM pg_database WHERE datname = $1', [databaseName]);
}

async function createDatabase(passwords, markerText) {
  await query(passwords, 'postgres',
    `CREATE DATABASE ${databaseName} OWNER ${owner} TEMPLATE template0 ALLOW_CONNECTIONS false CONNECTION LIMIT 8`, [], true);
  await query(passwords, 'postgres', `REVOKE ALL ON DATABASE ${databaseName} FROM PUBLIC`, [], true);
  await query(passwords, 'postgres', `GRANT CONNECT ON DATABASE ${databaseName} TO ${migrator}, ${runtime}`, [], true);
  await query(passwords, 'postgres', `COMMENT ON DATABASE ${databaseName} IS '${markerText}'`, [], true);
  await query(passwords, 'postgres', `ALTER DATABASE ${databaseName} ALLOW_CONNECTIONS true`, [], true);
  await query(passwords, databaseName,
    `ALTER SCHEMA public OWNER TO ${owner}; REVOKE ALL ON SCHEMA public FROM PUBLIC; `
    + `GRANT USAGE ON SCHEMA public TO ${migrator}, ${runtime}`, [], true);
}

async function dropDatabase(passwords) {
  const rows = await targetRows(passwords);
  if (rows.length === 0) return;
  assert.equal(classifyTarget(rows), 'disposable', 'Refusing to drop a database that is not spike-owned');
  await query(passwords, 'postgres',
    `SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = $1 AND pid <> pg_backend_pid()`,
    [databaseName], true);
  await query(passwords, 'postgres', `DROP DATABASE ${databaseName}`, [], true);
  assert.equal((await targetRows(passwords)).length, 0, 'Spike database still present after drop');
}

function mavenEnvironment(passwords) {
  const environment = {};
  for (const [key, value] of Object.entries(process.env)) {
    if (/^(AUTHORITY_PRO_|SPRING_|SERVER_|MANAGEMENT_|PG|FLYWAY_|JDBC_|HIKARI_|DATABASE_|DB_|COMPOSE_)/i.test(key)) continue;
    if (/^(JAVA_HOME|JAVA_TOOL_OPTIONS|JDK_JAVA_OPTIONS|_JAVA_OPTIONS|JAVA_OPTS|CLASSPATH|MAVEN_OPTS|MAVEN_ARGS|MVNW_USERNAME|MVNW_PASSWORD|MVNW_REPOURL|MVNW_VERBOSE|NODE_OPTIONS|NODE_PATH)$/i.test(key)) continue;
    environment[key] = value;
  }
  environment.JAVA_HOME = jdk;
  environment.MAVEN_SKIP_RC = 'true';
  environment.MAVEN_USER_HOME = join(root, 'tmp', 'l02', 'wrapper-home');
  environment.MAVEN_OPTS = '-Xmx192m -XX:MaxMetaspaceSize=128m -Djava.awt.headless=true';
  environment.LD_SPIKE_URL = 'jdbc:postgresql://127.0.0.1:5434/authority_pro_ld_spike';
  environment.LD_SPIKE_RUNTIME_PASSWORD = passwords[runtime];
  environment.LD_SPIKE_MIGRATOR_PASSWORD = passwords[migrator];
  if (typeof environment.LD_SPIKE_RUNTIME_PASSWORD !== 'string' || typeof environment.LD_SPIKE_MIGRATOR_PASSWORD !== 'string') {
    throw new Error('SPIKE_CREDENTIAL_MISSING runtime or migrator password unavailable');
  }
  return environment;
}

function runQualification(passwords) {
  mkdirSync(join(root, 'tmp', 'l02', 'wrapper-home'), { recursive: true });
  const argumentsForMaven = [
    '--batch-mode', '--no-transfer-progress', '--settings', '.mvn/settings.xml',
    '--global-settings', '.mvn/settings.xml', '-Dtest=Adr0006SpikeQualification', 'test',
  ];
  const result = spawnSync('cmd.exe', ['/d', '/s', '/c', `mvnw.cmd ${argumentsForMaven.join(' ')}`], {
    cwd: backendDirectory, env: mavenEnvironment(passwords), encoding: 'utf8', windowsHide: true,
    timeout: 600000, maxBuffer: 32 * 1024 * 1024,
  });
  const stdout = result.stdout ?? '';
  const stderr = result.stderr ?? '';
  const parsed = parseQualificationOutput(`${stdout}\n${stderr}`);
  return { status: result.status, error: result.error, stdout, stderr, parsed };
}

async function run(passwords) {
  guardMemory(freemem());
  const containers = protectedContainerSnapshot();
  const beforeMain = await fingerprint(passwords);
  const beforeIdentities = await identities(passwords);
  assert.ok(beforeIdentities.some(row => row.datname === mainDatabase), 'MAIN_DATABASE_MISSING authority_pro is absent');
  assert.ok(existsSync(jdk), 'JAVA_HOME_MISSING portable JDK 21.0.13+9 is required');
  const rows = await targetRows(passwords);
  const state = classifyTarget(rows);
  const runId = randomUUID();
  const markerText = state === 'disposable' ? rows[0].marker : `ld-spike-${runId}`;
  mkdirSync(directory, { recursive: true });
  let created = false;
  let outcome;
  try {
    if (state === 'disposable') await dropDatabase(passwords);
    await createDatabase(passwords, markerText);
    created = true;
    outcome = runQualification(passwords);
    const versions = outcome.parsed.versions;
    const parsedRows = outcome.parsed.rows;
    const matrix = {};
    let summary = '';
    if (outcome.error) {
      throw new Error(`MAVEN_SPAWN_FAILED ${outcome.error.message}`);
    }
    if (outcome.status !== 0) {
      const tail = redactSecrets(outcome.stdout.trim().split(/\r?\n/).slice(-25).join('\n'));
      throw new Error(`QUALIFICATION_FAILED status=${outcome.status}\n${tail}`);
    }
    const validated = validateEvidence({ versions, rows: parsedRows });
    for (const option of EXPECTED_OPTIONS) {
      const verdicts = validated.matrix[option].map(entry => `${entry.row}:${entry.verdict}`).join(',');
      matrix[option] = validated.matrix[option];
      summary += summary ? ' ' : '';
      summary += `option${option}=[${verdicts}]`;
    }
    outcome = { status: outcome.status, versions: validated.versions, matrix, summary };
  } finally {
    try {
      if (created) await dropDatabase(passwords);
    } finally {
      assert.deepEqual(protectedContainerSnapshot(), containers, 'Concurrent container lifecycle changes observed');
    }
  }
  const afterIdentities = await identities(passwords);
  const normalisedBefore = beforeIdentities.filter(row => row.datname !== databaseName);
  assert.deepEqual(afterIdentities, normalisedBefore, 'Database identities changed during the spike run');
  assert.equal(await fingerprint(passwords), beforeMain, 'Main database changed during the spike run');
  const evidencePath = join(directory, `run-${runId}.json`);
  writeFileSync(evidencePath, `${JSON.stringify({
    version: 1, runId, database: databaseName, marker: markerText, state, createdAt: new Date().toISOString(),
    mavenStatus: outcome.status, versions: outcome.versions, matrix: outcome.matrix,
    mainDatabaseUnchanged: true, otherDatabasesUnchanged: true, protectedContainersUnchanged: true,
    databaseDropped: true,
  }, null, 2)}\n`, { flag: 'wx', mode: 0o600 });
  console.log(`LD_SPIKE_OK run=${runId} ${outcome.summary}`);
  console.log(`LD_SPIKE_EVIDENCE tmp/ld-spike/run-${runId}.json`);
}

export async function main(args) {
  if (args.length !== 0) throw new Error('COMMAND_INVALID the spike tool takes no arguments');
  assert.equal(process.platform, 'win32', 'The spike tool requires the Windows workstation');
  validateDatabaseName(databaseName);
  const { passwords } = accessLocalEnvironment();
  await run(passwords);
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main(process.argv.slice(2)).catch(error => {
    console.error(`LD_SPIKE_FAILED ${redactSecrets(error && error.message ? error.message : error)}`);
    process.exitCode = 1;
  });
}
