import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { createHash, randomUUID } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { freemem } from 'node:os';
import { dirname, join } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';
import { fileURLToPath, pathToFileURL } from 'node:url';
import {
  openArchive, passphrasePolicy, readHidden, validateArchive, validateManifest, validateSourceHistory,
} from './backup-run.mjs';
import { accessLocalEnvironment } from './local-environment.mjs';
import { sanitizedEnvironment } from './local-data.mjs';
import { catalogSql, dumpHeaderValid, fingerprintDigest, flywaySql } from './restore-drill.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const evidenceDirectory = join(root, 'tmp', 'copy-rehearsal');
const container = 'authority-pro-postgres';
const admin = 'authority_pro_operator';
const source = 'authority_pro';
const databaseOwner = 'authority_pro_owner';
const migrator = 'authority_pro_migrator';
const runtime = 'authority_pro_runtime';
const copyDatabase = 'authority_pro_copy_rehearsal';
const projectDatabases = [source, copyDatabase, 'postgres'];
const jar = join(root, 'backend', 'target', 'authority-pro-backend-0.0.1-SNAPSHOT.jar');
const receiptPath = join(root, 'backend', 'target', 'packaged-artifact.sha256');
const jdk = join(root, 'tmp', 'l02', 'tooling', 'jdk-21.0.13+9');
const minimumMemory = 640 * 1024 * 1024;
const markerPattern = /^copy-rehearsal-[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const sha = value => createHash('sha256').update(value).digest('hex');

export const COPY_DATABASE = copyDatabase;
export const EXPECTED_MIGRATIONS = 10;

export function parseArguments(args) {
  assert.ok(Array.isArray(args) && ['restore', 'migrate', 'drop'].includes(args[0]),
    'The tool runs only as: restore --archive <absolute-file> | migrate | drop');
  const command = args[0];
  const allowed = command === 'restore' ? ['--archive'] : [];
  const parsed = { command };
  for (let index = 1; index < args.length; index += 2) {
    const flag = args[index];
    assert.ok(allowed.includes(flag), `Unexpected rehearsal argument ${String(flag).slice(0, 40)}`);
    const key = flag.slice(2);
    assert.ok(parsed[key] === undefined, `The ${key} is given once`);
    assert.ok(args[index + 1] !== undefined, `The ${key} is required`);
    parsed[key] = args[index + 1];
  }
  if (command === 'restore') assert.ok(parsed.archive !== undefined, 'The archive is required');
  return parsed;
}

export function markerFor(id) {
  assert.match(String(id), /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/,
    'REHEARSAL_ID_INVALID');
  return `copy-rehearsal-${id}`;
}

export function validateMainArchive(file, repositoryRoot = root) {
  const info = validateArchive(file, repositoryRoot);
  assert.equal(info.kind, 'main', 'COPY_ARCHIVE_NOT_MAIN only a sealed main-source archive may seed the copy');
  return info;
}

export function validateCopyManifest(manifest, name, archive) {
  validateManifest(manifest, name, archive);
  assert.equal(manifest.sourceKind, 'main', 'COPY_MANIFEST_NOT_MAIN');
  assert.equal(manifest.flyway.rows, 1, 'COPY_MANIFEST_NOT_V1 the sealed main archive must record V1 only');
  validateSourceHistory('main', manifest.flyway.history);
  assert.equal(manifest.audit, undefined, 'COPY_MANIFEST_AUDIT_PRESENT a V1 archive carries no audit block');
  return manifest;
}

export function classifyCopy(rows) {
  assert.ok(Array.isArray(rows), 'COPY_STATE_INVALID');
  assert.ok(rows.length <= 1, 'COPY_STATE_INVALID several rows match the fixed copy name');
  if (rows.length === 0) return 'absent';
  const [row] = rows;
  assert.equal(row.datname, copyDatabase, 'COPY_STATE_INVALID');
  assert.equal(row.db_owner, databaseOwner, 'COPY_STATE_INVALID the copy is not owned by the owner role');
  assert.ok(markerPattern.test(String(row.marker)), 'COPY_STATE_INVALID the database marker is not a rehearsal marker');
  return 'rehearsal';
}

export function requireRehearsalTarget(rows, evidencePresent) {
  assert.equal(classifyCopy(rows), 'rehearsal', 'COPY_TARGET_MISSING the rehearsed copy database does not exist');
  assert.ok(evidencePresent, 'COPY_REUSE_UNAUTHORIZED no passed restore evidence carries this copy marker');
  return rows[0].marker;
}

export function markerHasEvidence(marker, directory = evidenceDirectory) {
  if (!markerPattern.test(String(marker)) || !existsSync(directory)) return false;
  for (const name of readdirSync(directory).filter(entry => entry.endsWith('.json'))) {
    try {
      const record = JSON.parse(readFileSync(join(directory, name), 'utf8'));
      if (record && record.marker === marker && record.result === 'passed' && record.command === 'restore') {
        return true;
      }
    } catch {
      // Unreadable evidence never authorizes reuse of the copy.
    }
  }
  return false;
}

export function expectedMigrationCount(appliedBefore) {
  assert.ok(Number.isInteger(appliedBefore) && appliedBefore >= 1 && appliedBefore <= EXPECTED_MIGRATIONS,
    'COPY_HISTORY_INVALID the copy must record between V1 and V10');
  return EXPECTED_MIGRATIONS - appliedBefore;
}

export function validateMainHistory(lines) {
  assert.ok(Array.isArray(lines) && lines.length === 1,
    'MAIN_NOT_V1 the main database must record exactly one migration');
  const [rank, version, script, success] = String(lines[0]).split('|');
  assert.deepEqual([rank, version, success], ['1', '1', 'true'],
    'MAIN_NOT_V1 the main database migration history is not V1 success');
  assert.match(script, /^V1__/, 'MAIN_NOT_V1 the main database migration history is not V1');
  return lines[0];
}

export function copyHistoryCount(lines) {
  assert.ok(Array.isArray(lines) && lines.length >= 1 && lines.length <= EXPECTED_MIGRATIONS,
    'COPY_HISTORY_INVALID the copy Flyway history is not between V1 and V10');
  const [rank, version, , success] = String(lines[0]).split('|');
  assert.deepEqual([rank, version, success], ['1', '1', 'true'],
    'COPY_HISTORY_INVALID the copy is not a V1-derived database');
  return lines.length;
}

export function validateReceipt(text, digest) {
  assert.match(String(digest), /^[0-9a-f]{64}$/, 'COPY_ARTIFACT_INVALID');
  assert.equal(String(text ?? '').trim(), digest,
    'COPY_ARTIFACT_DRIFT the packaged receipt does not match the JAR');
  return digest;
}

export function rehearsalEnvironment(environment) {
  const env = sanitizedEnvironment(environment);
  env.AUTHORITY_PRO_MODE = 'migrate-local';
  env.AUTHORITY_PRO_DATABASE = copyDatabase;
  for (const key of Object.keys(env)) {
    assert.ok(!/^(AUTHORITY_PRO_(?!MODE$|DATABASE$)|SPRING_|SERVER_|MANAGEMENT_|PG|FLYWAY_|JDBC_|HIKARI_|DATABASE_|DB_|COMPOSE_)/i
      .test(key), 'ENVIRONMENT_OVERRIDE_FORBIDDEN');
  }
  return env;
}

export function migrationResult(status, stdout) {
  assert.equal(status, 0, 'COPY_MIGRATE_FAILED the packaged migrate-local invocation failed');
  const lines = String(stdout ?? '').split(/\r?\n/).filter(Boolean);
  const match = lines.map(line => line.match(/^MIGRATION_OK count=(\d+)$/)).find(Boolean);
  assert.ok(match, 'COPY_MIGRATE_UNEXPECTED the packaged migrate-local output is not recognized');
  return Number(match[1]);
}

function dockerEnvironment() {
  return sanitizedEnvironment(process.env);
}

function docker(args, input, timeout = 120000) {
  const result = spawnSync('docker', args, {
    cwd: root, env: dockerEnvironment(), input, windowsHide: true, timeout, maxBuffer: 128 * 1024 * 1024,
  });
  if (result.error || result.status !== 0) throw new Error(`Docker ${args[0]} failed; raw output withheld`);
  return result.stdout;
}

const inspect = format => docker(['inspect', '--format', format, container]).toString('utf8').trim();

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
  assert.ok(projectDatabases.includes(database), 'Unknown project database');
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

const readOnly = text => `SET default_transaction_read_only = on;\n${text}`;

const copyRowsSql = `SELECT datname || '|' || pg_get_userbyid(datdba) || '|' || `
  + `COALESCE(shobj_description(oid, 'pg_database'), '') FROM pg_database WHERE datname = '${copyDatabase}';`;

function copyRows(passwords) {
  const text = psql(passwords, 'postgres', copyRowsSql);
  if (!text) return [];
  return text.split('\n').filter(Boolean).map(line => {
    const [datname, dbOwner, marker = ''] = line.split('|');
    return { datname, db_owner: dbOwner, marker };
  });
}

function mainFingerprint(passwords) {
  const catalog = psql(passwords, source, readOnly(catalogSql)).split('\n');
  const flyway = psql(passwords, source, readOnly(flywaySql)).split('\n').filter(Boolean);
  validateMainHistory(flyway);
  return { catalog: fingerprintDigest(catalog), entries: catalog.length, flyway: flyway[0] };
}

function restoreCopy(passwords, body) {
  const input = Buffer.concat([Buffer.from(`${passwords[admin]}\n`), body]);
  try {
    docker(['exec', '-i', '--env', 'PGPASSFILE=/nonexistent-authority-pro-password-file',
      container, 'sh', '-c', shellScript, 'sh', 'pg_restore', '--no-password', '--host=127.0.0.1',
      '--port=5432', `--username=${admin}`, `--dbname=${copyDatabase}`,
      '--single-transaction', '--exit-on-error'], input);
  } finally {
    input.fill(0);
  }
}

function writeEvidence(record) {
  mkdirSync(evidenceDirectory, { recursive: true });
  const file = join(evidenceDirectory, `${record.id}.json`);
  writeFileSync(file, `${JSON.stringify(record, null, 2)}\n`, 'utf8');
  return file;
}

function stopStarted(started) {
  if (!started) return [];
  try {
    docker(['stop', container], undefined, 60000);
    return [];
  } catch {
    return ['container retained running'];
  }
}

async function executeRestore(archiveInfo, manifest, plain) {
  assert.ok(freemem() >= minimumMemory, 'MEMORY_GUARD_REFUSED free memory is below 640 MiB');
  const { state, passwords } = accessLocalEnvironment();
  const id = randomUUID();
  const marker = markerFor(id);
  const record = {
    version: 1,
    id,
    at: new Date().toISOString(),
    command: 'restore',
    archive: { name: archiveInfo.name, bytes: manifest.bytes, sha256: manifest.archiveSha256 },
    archiveCreatedAt: manifest.createdAt,
    source: manifest.source,
    sourceKind: manifest.sourceKind,
    target: copyDatabase,
    marker,
    result: 'failed',
    phase: 'preflight',
    startedByTool: false,
    scope: 'restore of a sealed main V1 archive into a disposable copy for rehearsal; local test scope; '
      + 'not a main migration; not off-host; no RPO/RTO acceptance',
  };
  let started = false;
  let created = false;
  let primary;
  const startedAt = Date.now();
  try {
    started = await ensureRunning(state.id);
    record.startedByTool = started;
    record.phase = 'preflight';
    const rows = copyRows(passwords);
    assert.equal(rows.length, 0, 'COPY_TARGET_EXISTS inspect the existing database before any new restore');
    const before = mainFingerprint(passwords);
    record.main = { before };
    record.phase = 'create';
    psql(passwords, 'postgres',
      `CREATE DATABASE ${copyDatabase} WITH OWNER ${databaseOwner} TEMPLATE template0;`, 60000);
    created = true;
    record.phase = 'restore';
    const mark = Date.now();
    restoreCopy(passwords, plain);
    record.durationsMs = { restore: Date.now() - mark };
    plain.fill(0);
    record.phase = 'verify';
    const targetCatalog = psql(passwords, copyDatabase, readOnly(catalogSql)).split('\n');
    const targetFlyway = psql(passwords, copyDatabase, readOnly(flywaySql)).split('\n').filter(Boolean);
    record.match = {
      catalog: targetCatalog.length === manifest.catalog.entries
        && fingerprintDigest(targetCatalog) === manifest.catalog.sha256,
      flyway: targetFlyway.length === manifest.flyway.rows
        && JSON.stringify(targetFlyway) === JSON.stringify(manifest.flyway.history),
    };
    assert.ok(record.match.catalog, 'COPY_RESTORE_CATALOG_MISMATCH the restored catalog differs from the manifest');
    assert.ok(record.match.flyway, 'COPY_RESTORE_FLYWAY_MISMATCH the restored Flyway history differs from the manifest');
    record.match.audit = null;
    record.phase = 'harden';
    psql(passwords, 'postgres',
      `REVOKE ALL ON DATABASE ${copyDatabase} FROM PUBLIC; `
      + `GRANT CONNECT ON DATABASE ${copyDatabase} TO ${migrator}, ${runtime}; `
      + `ALTER DATABASE ${copyDatabase} CONNECTION LIMIT 8; `
      + `COMMENT ON DATABASE ${copyDatabase} IS '${marker}';`, 30000);
    psql(passwords, copyDatabase,
      `ALTER SCHEMA public OWNER TO ${databaseOwner}; `
      + `REVOKE ALL ON SCHEMA public FROM PUBLIC; `
      + `GRANT USAGE ON SCHEMA public TO ${migrator}, ${runtime};`, 30000);
    record.phase = 'verify';
    const after = mainFingerprint(passwords);
    record.main.after = after;
    assert.deepEqual(after, record.main.before,
      'MAIN_CHANGED the main database fingerprint changed during the restore');
    record.databaseRetained = true;
    record.result = 'passed';
    record.phase = 'done';
  } catch (error) {
    primary = error;
  } finally {
    plain.fill(0);
    const cleanup = [];
    if (created && record.result !== 'passed') {
      try {
        psql(passwords, 'postgres', `DROP DATABASE IF EXISTS ${copyDatabase} WITH (FORCE);`, 60000);
      } catch {
        cleanup.push('copy database retained');
      }
    }
    cleanup.push(...stopStarted(started));
    record.durationsMs = { ...record.durationsMs, total: Date.now() - startedAt };
    if (cleanup.length) {
      record.cleanup = cleanup;
      record.result = 'failed';
      if (record.phase === 'done') record.phase = 'cleanup';
    }
    const file = writeEvidence(record);
    if (primary || cleanup.length) {
      process.stderr.write(`COPY_REHEARSAL_FAILED phase=${record.phase} evidence=${file}\n`);
      if (primary) process.stderr.write(`${String(primary.message).slice(0, 300)}\n`);
      process.exitCode = 1;
    } else {
      process.stdout.write(`COPY_REHEARSAL_RESTORE_OK copy=${copyDatabase} marker=${marker} `
        + `restoreMs=${record.durationsMs.restore} evidence=${file}\n`);
    }
  }
}

async function executeMigrate() {
  const jarBytes = readFileSync(jar);
  const digest = sha(jarBytes);
  validateReceipt(readFileSync(receiptPath, 'utf8'), digest);
  const java = join(jdk, 'bin', 'java.exe');
  assert.ok(existsSync(java), 'COPY_JDK_MISSING the pinned JDK is not installed');
  assert.ok(freemem() >= minimumMemory, 'MEMORY_GUARD_REFUSED free memory is below 640 MiB');
  const { state, passwords } = accessLocalEnvironment();
  const id = randomUUID();
  const record = {
    version: 1,
    id,
    at: new Date().toISOString(),
    command: 'migrate',
    target: copyDatabase,
    marker: null,
    artifact: { jarSha256: digest },
    result: 'failed',
    phase: 'preflight',
    startedByTool: false,
    scope: 'packaged migrate-local on the disposable copy of the sealed main V1 archive; local test scope; '
      + 'not a main migration; not off-host; no RPO/RTO acceptance',
  };
  let started = false;
  let primary;
  const startedAt = Date.now();
  try {
    started = await ensureRunning(state.id);
    record.startedByTool = started;
    record.phase = 'inspect';
    const rows = copyRows(passwords);
    const marker = requireRehearsalTarget(rows, rows.length === 1 && markerHasEvidence(rows[0].marker));
    record.marker = marker;
    const before = mainFingerprint(passwords);
    record.main = { before };
    const historyBefore = psql(passwords, copyDatabase, readOnly(flywaySql)).split('\n').filter(Boolean);
    const appliedBefore = copyHistoryCount(historyBefore);
    record.historyBefore = appliedBefore;
    const expected = expectedMigrationCount(appliedBefore);
    record.phase = 'migrate';
    mkdirSync(evidenceDirectory, { recursive: true });
    const input = Buffer.from(`${passwords[migrator]}\n`);
    let result;
    const mark = Date.now();
    try {
      result = spawnSync(java, ['-Xmx256m', '-XX:MaxMetaspaceSize=128m', '-Djava.awt.headless=true',
        '-XX:-CreateCoredumpOnCrash', '-XX:ErrorFile=NUL', '-jar', jar], {
        cwd: evidenceDirectory, windowsHide: true, timeout: 120000, maxBuffer: 8 * 1024 * 1024,
        env: rehearsalEnvironment(process.env), input,
      });
    } finally {
      input.fill(0);
    }
    const count = migrationResult(result.status, result.stdout?.toString('utf8') ?? '');
    record.durationsMs = { migrate: Date.now() - mark };
    record.migrationsExecuted = count;
    assert.equal(count, expected,
      `COPY_MIGRATE_COUNT_UNEXPECTED expected ${expected} migration(s), observed ${count}`);
    record.phase = 'verify';
    const historyAfter = psql(passwords, copyDatabase, readOnly(flywaySql)).split('\n').filter(Boolean);
    assert.equal(historyAfter.length, EXPECTED_MIGRATIONS,
      'COPY_MIGRATION_INCOMPLETE the copy does not carry every released migration');
    record.historyAfter = historyAfter.length;
    const after = mainFingerprint(passwords);
    record.main.after = after;
    assert.deepEqual(after, record.main.before,
      'MAIN_CHANGED the main database fingerprint changed during the migration');
    record.mainUnchanged = true;
    record.result = 'passed';
    record.phase = 'done';
  } catch (error) {
    primary = error;
  } finally {
    const cleanup = stopStarted(started);
    record.durationsMs = { ...record.durationsMs, total: Date.now() - startedAt };
    if (cleanup.length) {
      record.cleanup = cleanup;
      record.result = 'failed';
      if (record.phase === 'done') record.phase = 'cleanup';
    }
    const file = writeEvidence(record);
    if (primary || cleanup.length) {
      process.stderr.write(`COPY_REHEARSAL_FAILED phase=${record.phase} evidence=${file}\n`);
      if (primary) process.stderr.write(`${String(primary.message).slice(0, 300)}\n`);
      process.exitCode = 1;
    } else {
      process.stdout.write(`COPY_REHEARSAL_MIGRATE_OK count=${record.migrationsExecuted} `
        + `history=${record.historyAfter} evidence=${file}\n`);
    }
  }
}

async function executeDrop() {
  assert.ok(freemem() >= minimumMemory, 'MEMORY_GUARD_REFUSED free memory is below 640 MiB');
  const { state, passwords } = accessLocalEnvironment();
  const id = randomUUID();
  const record = {
    version: 1,
    id,
    at: new Date().toISOString(),
    command: 'drop',
    target: copyDatabase,
    marker: null,
    result: 'failed',
    phase: 'preflight',
    startedByTool: false,
    scope: 'drop of the disposable copy created by the copy-rehearsal tool; local test scope; '
      + 'not a main migration; not off-host; no RPO/RTO acceptance',
  };
  let started = false;
  let primary;
  const startedAt = Date.now();
  try {
    started = await ensureRunning(state.id);
    record.startedByTool = started;
    record.phase = 'inspect';
    const rows = copyRows(passwords);
    const marker = requireRehearsalTarget(rows, rows.length === 1 && markerHasEvidence(rows[0].marker));
    record.marker = marker;
    const before = mainFingerprint(passwords);
    record.main = { before };
    record.phase = 'drop';
    psql(passwords, 'postgres', `DROP DATABASE IF EXISTS ${copyDatabase} WITH (FORCE);`, 60000);
    record.dropped = true;
    record.phase = 'verify';
    assert.equal(copyRows(passwords).length, 0, 'COPY_DROP_INCOMPLETE the copy database is still present');
    const after = mainFingerprint(passwords);
    record.main.after = after;
    assert.deepEqual(after, record.main.before,
      'MAIN_CHANGED the main database fingerprint changed during the drop');
    record.mainUnchanged = true;
    record.result = 'passed';
    record.phase = 'done';
  } catch (error) {
    primary = error;
  } finally {
    const cleanup = stopStarted(started);
    record.durationsMs = { total: Date.now() - startedAt };
    if (cleanup.length) {
      record.cleanup = cleanup;
      record.result = 'failed';
      if (record.phase === 'done') record.phase = 'cleanup';
    }
    const file = writeEvidence(record);
    if (primary || cleanup.length) {
      process.stderr.write(`COPY_REHEARSAL_FAILED phase=${record.phase} evidence=${file}\n`);
      if (primary) process.stderr.write(`${String(primary.message).slice(0, 300)}\n`);
      process.exitCode = 1;
    } else {
      process.stdout.write(`COPY_REHEARSAL_DROP_OK marker=${record.marker} evidence=${file}\n`);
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
      const parsed = parseArguments(process.argv.slice(2));
      if (parsed.command === 'restore') {
        const archiveInfo = validateMainArchive(parsed.archive);
        const archiveBytes = readFileSync(archiveInfo.path);
        const manifest = validateCopyManifest(
          JSON.parse(readFileSync(archiveInfo.manifestPath, 'utf8')), archiveInfo.name, archiveBytes);
        const passphrase = passphrasePolicy(await readHidden('Archive passphrase: '));
        const plain = openArchive(passphrase, archiveBytes);
        try {
          assert.equal(sha(plain), manifest.dumpSha256,
            'COPY_ARCHIVE_PLAINTEXT_MISMATCH the archive plaintext differs from its manifest');
          assert.ok(dumpHeaderValid(plain), 'COPY_ARCHIVE_DUMP_INVALID the archive is not a bounded PostgreSQL custom archive');
          await executeRestore(archiveInfo, manifest, plain);
        } finally {
          plain.fill(0);
        }
      } else if (parsed.command === 'migrate') {
        await executeMigrate();
      } else {
        await executeDrop();
      }
    } catch (error) {
      process.stderr.write(`COPY_REHEARSAL_REFUSED ${String(error.message).slice(0, 200)}\n`);
      process.exitCode = 2;
    }
  }
}
