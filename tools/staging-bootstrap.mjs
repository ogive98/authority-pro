import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { freemem } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { accessLocalEnvironment } from './local-environment.mjs';
import { sanitizedEnvironment } from './local-data.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const evidenceDirectory = join(root, 'tmp', 'staging-bootstrap');
const container = 'authority-pro-postgres';
const admin = 'authority_pro_operator';
const owner = 'authority_pro_owner';
const migrator = 'authority_pro_migrator';
const runtime = 'authority_pro_runtime';
export const STAGING_DATABASE = 'authority_pro_staging';
export const EXPECTED_MIGRATIONS = 14;
const host = '127.0.0.1';
const port = 5434;
const marker = 'authority-pro-staging-local';
const jar = join(root, 'backend', 'target', 'authority-pro-backend-0.0.1-SNAPSHOT.jar');
const receiptPath = join(root, 'backend', 'target', 'packaged-artifact.sha256');
const jdk = join(root, 'tmp', 'l02', 'tooling', 'jdk-21.0.13+9');
const minimumMemory = 640 * 1024 * 1024;
const sha = value => createHash('sha256').update(value).digest('hex');

export function parseArguments(args) {
  assert.ok(
    Array.isArray(args) && args.length === 1 && ['prepare', 'verify'].includes(args[0]),
    'The tool runs only as: prepare | verify');
  return args[0];
}

export function assertAllowedDatabase(database) {
  assert.ok(
    database === 'postgres' || database === STAGING_DATABASE,
    'STAGING_DATABASE_INVALID only the local catalog and the fixed staging database may be targeted');
  return database;
}

export function parseTargetRows(text) {
  return String(text ?? '').split(/\r?\n/).filter(Boolean).map(line => {
    const [datname, dbOwner, databaseMarker = '', allowConnections = '', connectionLimit = ''] = line.split('|');
    return {
      datname,
      db_owner: dbOwner,
      marker: databaseMarker,
      allowconn: allowConnections,
      connlimit: connectionLimit,
    };
  });
}

export function classifyTarget(rows) {
  assert.ok(Array.isArray(rows), 'STAGING_DATABASE_INVALID');
  assert.ok(rows.length <= 1, 'STAGING_DATABASE_INVALID duplicate catalog rows');
  if (rows.length === 0) return 'absent';
  const [row] = rows;
  assert.equal(row.datname, STAGING_DATABASE, 'STAGING_DATABASE_INVALID');
  assert.equal(
    row.db_owner,
    owner,
    'STAGING_DATABASE_INVALID the existing staging database is not owned by authority_pro_owner');
  assert.equal(
    row.marker,
    marker,
    'STAGING_DATABASE_INVALID the existing staging database marker is not recognized');
  return 'present';
}

export function parseHistory(text) {
  return String(text ?? '').split(/\r?\n/).filter(Boolean).map(line => {
    const [version, success, type, checksum] = line.split('|');
    return { version, success, type, checksum };
  });
}

export function validateHistory(rows) {
  assert.ok(Array.isArray(rows), 'STAGING_HISTORY_INVALID');
  assert.equal(
    rows.length,
    EXPECTED_MIGRATIONS,
    `STAGING_HISTORY_INVALID the staging database must carry V1 through V${EXPECTED_MIGRATIONS}`);
  rows.forEach((row, index) => {
    assert.equal(row.version, String(index + 1), 'STAGING_HISTORY_INVALID unexpected migration version');
    assert.equal(row.success, 'true', 'STAGING_HISTORY_INVALID failed migration in history');
    assert.equal(row.type, 'SQL', 'STAGING_HISTORY_INVALID unexpected migration type');
    assert.equal(row.checksum, 'true', 'STAGING_HISTORY_INVALID missing migration checksum');
  });
  return rows.length;
}

export function validateReceipt(text, digest) {
  assert.match(String(digest), /^[0-9a-f]{64}$/, 'STAGING_ARTIFACT_INVALID');
  assert.equal(
    String(text ?? '').trim(),
    digest,
    'STAGING_ARTIFACT_DRIFT the packaged receipt does not match the JAR');
  return digest;
}

export function stagingEnvironment(environment, mode = 'migrate-staging-local') {
  assert.ok(
    mode === 'migrate-staging-local' || mode === 'verify-staging-local',
    'STAGING_MODE_INVALID');
  const env = sanitizedEnvironment(environment);
  env.AUTHORITY_PRO_MODE = mode;
  env.AUTHORITY_PRO_DB_HOST = host;
  env.AUTHORITY_PRO_DB_PORT = String(port);
  for (const key of Object.keys(env)) {
    assert.ok(
      !/^(AUTHORITY_PRO_(?!MODE$|DB_HOST$|DB_PORT$)|SPRING_|SERVER_|MANAGEMENT_|PG|FLYWAY_|JDBC_|HIKARI_|DATABASE_|DB_|COMPOSE_)/i
        .test(key),
      'ENVIRONMENT_OVERRIDE_FORBIDDEN');
  }
  return env;
}

export function migrationResult(status, stdout) {
  assert.equal(status, 0, 'STAGING_MIGRATE_FAILED the packaged migrate-staging-local invocation failed');
  const lines = String(stdout ?? '').split(/\r?\n/).filter(Boolean);
  const match = lines.map(line => line.match(/^MIGRATION_OK count=(\d+)$/)).find(Boolean);
  assert.ok(match, 'STAGING_MIGRATE_UNEXPECTED the packaged migrate-staging-local output is not recognized');
  return Number(match[1]);
}

export function verificationResult(status, stdout) {
  assert.equal(status, 0, 'STAGING_VERIFY_FAILED the packaged verify-staging-local invocation failed');
  const lines = String(stdout ?? '').split(/\r?\n/).filter(Boolean);
  assert.equal(
    lines.filter(line => line === 'STAGING_DATABASE_OK').length,
    1,
    'STAGING_VERIFY_UNEXPECTED the packaged verify-staging-local output is not recognized');
  return 'STAGING_DATABASE_OK';
}

function docker(args, input, timeout = 120000) {
  const result = spawnSync('docker', args, {
    cwd: root,
    env: sanitizedEnvironment(process.env),
    input,
    windowsHide: true,
    timeout,
    maxBuffer: 128 * 1024 * 1024,
  });
  if (result.error || result.status !== 0) throw new Error(`Docker ${args[0]} failed; raw output withheld`);
  return result.stdout;
}

function assertRunning() {
  const running = docker(['container', 'inspect', '--format', '{{.State.Running}}', container])
    .toString('utf8')
    .trim();
  assert.equal(running, 'true', 'STAGING_ENVIRONMENT_STOPPED start the verified local PostgreSQL environment');
}

const shellScript = 'unset PGPASSWORD PGSERVICE PGSERVICEFILE PGHOSTADDR; IFS= read -r PGPASSWORD; '
  + 'export PGPASSWORD; exec "$@"';

function psql(passwords, database, text, timeout = 30000) {
  assertAllowedDatabase(database);
  assert.ok(typeof text === 'string' && text.length > 0, 'STAGING_QUERY_INVALID');
  const input = Buffer.concat([Buffer.from(`${passwords[admin]}\n`), Buffer.from(text)]);
  try {
    return docker(['exec', '-i', '--env', 'PGPASSFILE=/nonexistent-authority-pro-password-file',
      container, 'sh', '-c', shellScript, 'sh', 'psql', '--no-psqlrc', '--no-password',
      '--host=127.0.0.1', '--port=5432', `--username=${admin}`, `--dbname=${database}`,
      '--set=ON_ERROR_STOP=1', '--set=VERBOSITY=sqlstate', '--quiet', '--tuples-only', '--no-align'],
    input, timeout).toString('utf8').trim();
  } finally {
    input.fill(0);
  }
}

const readOnly = text => `SET default_transaction_read_only = on;\n${text}`;

const targetRowsSql = `SELECT datname || '|' || pg_get_userbyid(datdba) || '|' || `
  + `COALESCE(shobj_description(oid, 'pg_database'), '') || '|' || datallowconn::text || '|' || `
  + `datconnlimit::text FROM pg_database WHERE datname = '${STAGING_DATABASE}';`;

const historySql = `SELECT version || '|' || success::text || '|' || type || '|' || `
  + `(checksum IS NOT NULL)::text FROM public.flyway_schema_history ORDER BY installed_rank;`;

function targetRows(passwords, readOnlyQuery = false) {
  const text = psql(passwords, 'postgres', readOnlyQuery ? readOnly(targetRowsSql) : targetRowsSql);
  return parseTargetRows(text);
}

function readHistory(passwords) {
  const exists = psql(
    passwords,
    STAGING_DATABASE,
    readOnly("SELECT to_regclass('public.flyway_schema_history') IS NOT NULL;"));
  if (exists !== 't') throw new Error('STAGING_HISTORY_MISSING the staging database is not migrated');
  const text = psql(passwords, STAGING_DATABASE, readOnly(historySql));
  return validateHistory(parseHistory(text));
}

function hardenTarget(passwords) {
  psql(
    passwords,
    'postgres',
    `REVOKE ALL ON DATABASE ${STAGING_DATABASE} FROM PUBLIC; `
      + `GRANT CONNECT ON DATABASE ${STAGING_DATABASE} TO ${migrator}, ${runtime}; `
      + `ALTER DATABASE ${STAGING_DATABASE} CONNECTION LIMIT 8; `
      + `COMMENT ON DATABASE ${STAGING_DATABASE} IS '${marker}'; `
      + `ALTER DATABASE ${STAGING_DATABASE} ALLOW_CONNECTIONS true;`,
    30000);
  psql(
    passwords,
    STAGING_DATABASE,
    `ALTER SCHEMA public OWNER TO ${owner}; `
      + 'REVOKE ALL ON SCHEMA public FROM PUBLIC; '
      + `GRANT USAGE ON SCHEMA public TO ${migrator}, ${runtime}; `
      + `ALTER DEFAULT PRIVILEGES FOR ROLE ${owner} REVOKE EXECUTE ON FUNCTIONS FROM PUBLIC; `
      + `ALTER DEFAULT PRIVILEGES FOR ROLE ${owner} REVOKE USAGE ON TYPES FROM PUBLIC;`,
    30000);
}

function runPackaged(password, mode, validate) {
  const java = join(jdk, 'bin', process.platform === 'win32' ? 'java.exe' : 'java');
  assert.ok(existsSync(java), 'STAGING_JDK_MISSING the pinned JDK is not installed');
  assert.ok(freemem() >= minimumMemory, 'MEMORY_GUARD_REFUSED free memory is below 640 MiB');
  mkdirSync(evidenceDirectory, { recursive: true });
  const input = Buffer.from(`${password}\n`);
  let result;
  try {
    result = spawnSync(java, ['-Xmx256m', '-XX:MaxMetaspaceSize=128m', '-Djava.awt.headless=true',
      '-XX:-CreateCoredumpOnCrash', '-XX:ErrorFile=NUL', '-jar', jar], {
      cwd: evidenceDirectory,
      windowsHide: true,
      timeout: 120000,
      maxBuffer: 8 * 1024 * 1024,
      env: stagingEnvironment(process.env, mode),
      input,
    });
  } finally {
    input.fill(0);
  }
  if (result.error) throw new Error('STAGING_PACKAGED_FAILED the packaged invocation could not complete');
  return validate(result.status, result.stdout?.toString('utf8') ?? '');
}

function verifyArtifact() {
  assert.ok(existsSync(jar), 'STAGING_ARTIFACT_MISSING the packaged JAR is not built');
  assert.ok(existsSync(receiptPath), 'STAGING_ARTIFACT_MISSING the packaged receipt is not built');
  const digest = sha(readFileSync(jar));
  validateReceipt(readFileSync(receiptPath, 'utf8'), digest);
  return digest;
}

function writeEvidence(record) {
  mkdirSync(evidenceDirectory, { recursive: true });
  const file = join(evidenceDirectory, `${record.command}-${Date.now()}.json`);
  writeFileSync(file, `${JSON.stringify(record, null, 2)}\n`, 'utf8');
  return file;
}

function prepare() {
  assert.ok(freemem() >= minimumMemory, 'MEMORY_GUARD_REFUSED free memory is below 640 MiB');
  const digest = verifyArtifact();
  const { state, passwords } = accessLocalEnvironment();
  assertRunning();
  const before = classifyTarget(targetRows(passwords));
  let created = false;
  if (before === 'absent') {
    psql(
      passwords,
      'postgres',
      `CREATE DATABASE ${STAGING_DATABASE} WITH OWNER ${owner} TEMPLATE template0 `
        + 'ALLOW_CONNECTIONS false CONNECTION LIMIT 8;',
      60000);
    created = true;
  }
  hardenTarget(passwords);
  const migrationsExecuted = runPackaged(
    passwords[migrator], 'migrate-staging-local', migrationResult);
  const rows = targetRows(passwords);
  assert.equal(classifyTarget(rows), 'present');
  assert.equal(rows[0].allowconn, 'true', 'STAGING_DATABASE_INVALID the staging database is not connectable');
  const historyCount = readHistory(passwords);
  runPackaged(passwords[runtime], 'verify-staging-local', verificationResult);
  const file = writeEvidence({
    version: 1,
    at: new Date().toISOString(),
    command: 'prepare',
    environmentId: state.id,
    target: STAGING_DATABASE,
    created,
    migrationsExecuted,
    migrationsApplied: historyCount,
    artifact: { jarSha256: digest },
    runtimeVerified: true,
    result: 'passed',
    scope: 'local staging database only; main authority_pro is never targeted by this tool',
  });
  console.log(`STAGING_BOOTSTRAP_OK target=${STAGING_DATABASE} created=${created} `
    + `migrations=${migrationsExecuted} history=${historyCount} evidence=${file}`);
}

function verify() {
  const digest = verifyArtifact();
  const { state, passwords } = accessLocalEnvironment();
  assertRunning();
  const rows = targetRows(passwords, true);
  assert.equal(
    classifyTarget(rows),
    'present',
    `STAGING_TARGET_MISSING the fixed ${STAGING_DATABASE} database does not exist`);
  assert.equal(rows[0].allowconn, 'true', 'STAGING_DATABASE_INVALID the staging database is not connectable');
  const historyCount = readHistory(passwords);
  runPackaged(passwords[runtime], 'verify-staging-local', verificationResult);
  const file = writeEvidence({
    version: 1,
    at: new Date().toISOString(),
    command: 'verify',
    environmentId: state.id,
    target: STAGING_DATABASE,
    migrationsApplied: historyCount,
    artifact: { jarSha256: digest },
    runtimeVerified: true,
    result: 'passed',
    scope: 'local staging database only; main authority_pro is never targeted by this tool',
  });
  console.log(`STAGING_VERIFY_OK target=${STAGING_DATABASE} history=${historyCount} evidence=${file}`);
}

const invokedDirectly = process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href;

if (invokedDirectly) {
  try {
    const command = parseArguments(process.argv.slice(2));
    if (command === 'prepare') prepare();
    else verify();
  } catch (error) {
    process.stderr.write(`STAGING_BOOTSTRAP_REFUSED ${String(error.message).slice(0, 300)}\n`);
    process.exitCode = 2;
  }
}
