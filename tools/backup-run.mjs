import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import {
  createCipheriv, createDecipheriv, createHash, randomBytes, randomUUID, scryptSync,
} from 'node:crypto';
import {
  existsSync, lstatSync, mkdirSync, readFileSync, readdirSync, renameSync, unlinkSync, writeFileSync,
} from 'node:fs';
import { basename, dirname, isAbsolute, join, resolve, sep } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { accessLocalEnvironment } from './local-environment.mjs';
import { catalogSql, dumpHeaderValid, fingerprintDigest, flywaySql } from './restore-drill.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const evidenceDirectory = join(root, 'tmp', 'backup-run');
const container = 'authority-pro-postgres';
const admin = 'authority_pro_operator';
const source = 'authority_pro';
const target = 'authority_pro_restore_drill';
const magic = Buffer.from('APBK1\n', 'ascii');
const kdf = { algorithm: 'scrypt', N: 32768, r: 8, p: 1, keyBytes: 32, maxmem: 64 * 1024 * 1024 };
const namePattern = /^authority_pro-v1-(\d{8}T\d{6}Z)-([0-9a-f]{8})\.dump\.apb$/;
const maxDump = 64 * 1024 * 1024;
const sha = value => createHash('sha256').update(value).digest('hex');

export const RETAIN = 30;
export const SOURCE = source;
export const LITE = { rpoMs: 24 * 60 * 60 * 1000, rtoMs: 4 * 60 * 60 * 1000 };

export function parseArguments(args) {
  assert.ok(Array.isArray(args) && (args[0] === 'create' || args[0] === 'verify'),
    'The tool runs only as: create --destination <absolute-directory> | verify --archive <absolute-file>');
  const command = args[0];
  const flag = command === 'create' ? '--destination' : '--archive';
  const key = flag.slice(2);
  let value;
  for (let index = 1; index < args.length; index += 2) {
    assert.equal(args[index], flag, `Unexpected backup argument ${String(args[index]).slice(0, 40)}`);
    assert.ok(value === undefined, `The ${key} is given once`);
    value = args[index + 1];
    assert.ok(value !== undefined, `The ${key} is required`);
  }
  assert.ok(value !== undefined, `The ${key} is required`);
  return { command, [key]: value };
}

function outsideRepository(resolved, repositoryRoot) {
  const repository = resolve(repositoryRoot);
  return resolved !== repository && !resolved.startsWith(repository + sep);
}

export function validateDestination(value, repositoryRoot = root) {
  assert.equal(typeof value, 'string', 'DESTINATION_REQUIRED');
  assert.ok(value.length > 0 && value.length <= 1024 && isAbsolute(value), 'DESTINATION_NOT_ABSOLUTE');
  assert.ok(!/[\r\n\0]/.test(value), 'DESTINATION_INVALID');
  const resolved = resolve(value);
  assert.ok(outsideRepository(resolved, repositoryRoot), 'DESTINATION_INSIDE_REPOSITORY');
  assert.ok(existsSync(resolved), 'DESTINATION_MISSING');
  const stat = lstatSync(resolved);
  assert.ok(stat.isDirectory() && !stat.isSymbolicLink(), 'DESTINATION_NOT_A_DIRECTORY');
  return resolved;
}

export function validateArchive(value, repositoryRoot = root) {
  assert.equal(typeof value, 'string', 'ARCHIVE_REQUIRED');
  assert.ok(value.length > 0 && value.length <= 1024 && isAbsolute(value), 'ARCHIVE_NOT_ABSOLUTE');
  assert.ok(!/[\r\n\0]/.test(value), 'ARCHIVE_INVALID');
  const resolved = resolve(value);
  assert.ok(outsideRepository(resolved, repositoryRoot), 'ARCHIVE_INSIDE_REPOSITORY');
  assert.ok(existsSync(resolved), 'ARCHIVE_MISSING');
  const stat = lstatSync(resolved);
  assert.ok(stat.isFile() && !stat.isSymbolicLink(), 'ARCHIVE_NOT_A_FILE');
  const name = basename(resolved);
  assert.match(name, namePattern, 'ARCHIVE_NAME_INVALID');
  const manifestPath = `${resolved}.json`;
  assert.ok(existsSync(manifestPath), 'ARCHIVE_MANIFEST_MISSING');
  return { path: resolved, name, manifestPath };
}

export function passphrasePolicy(value) {
  assert.equal(typeof value, 'string', 'PASSPHRASE_REQUIRED');
  assert.ok(value.length >= 16 && value.length <= 1024, 'PASSPHRASE_LENGTH');
  assert.ok(value.trim().length > 0 && !/[\r\n]/.test(value), 'PASSPHRASE_INVALID');
  return value;
}

const compact = date => date.toISOString().replace(/[-:]/g, '').replace(/\.\d{3}Z$/, 'Z');

export function archiveName(date, id) {
  assert.ok(date instanceof Date && !Number.isNaN(date.getTime()), 'ARCHIVE_DATE_INVALID');
  assert.match(id, /^[0-9a-f]{8}$/, 'ARCHIVE_ID_INVALID');
  const name = `authority_pro-v1-${compact(date)}-${id}.dump.apb`;
  assert.match(name, namePattern, 'ARCHIVE_NAME_INVALID');
  return name;
}

export function retentionPlan(names, keep = RETAIN) {
  assert.ok(Array.isArray(names), 'RETENTION_NAMES_INVALID');
  assert.ok(Number.isInteger(keep) && keep >= 1 && keep <= 365, 'RETENTION_INVALID');
  const archives = names.filter(name => namePattern.test(name)).sort((left, right) => right.localeCompare(left));
  return { kept: archives.slice(0, keep), removed: archives.slice(keep) };
}

export function validateManifest(manifest, name, archive) {
  assert.ok(manifest && typeof manifest === 'object', 'MANIFEST_INVALID');
  assert.equal(manifest.version, 1, 'MANIFEST_VERSION');
  assert.equal(manifest.archive, name, 'MANIFEST_NAME');
  assert.equal(manifest.cipher, 'aes-256-gcm', 'MANIFEST_CIPHER');
  assert.ok(Number.isInteger(manifest.bytes) && manifest.bytes === archive.length, 'MANIFEST_BYTES');
  assert.equal(manifest.archiveSha256, sha(archive), 'MANIFEST_ARCHIVE_SHA256');
  assert.match(String(manifest.dumpSha256), /^[0-9a-f]{64}$/, 'MANIFEST_DUMP_SHA256');
  assert.ok(manifest.catalog && /^[0-9a-f]{64}$/.test(String(manifest.catalog.sha256))
    && Number.isInteger(manifest.catalog.entries) && manifest.catalog.entries >= 0, 'MANIFEST_CATALOG');
  assert.ok(manifest.flyway && Number.isInteger(manifest.flyway.rows) && Array.isArray(manifest.flyway.history),
    'MANIFEST_FLYWAY');
  assert.ok(!Number.isNaN(Date.parse(manifest.createdAt)), 'MANIFEST_DATE');
  return manifest;
}

export function recoveryWindows(createdAt, now = new Date()) {
  const created = Date.parse(createdAt);
  assert.ok(!Number.isNaN(created), 'MANIFEST_DATE');
  const ageMs = Math.max(0, now.getTime() - created);
  return { ageMs, withinRpo: ageMs <= LITE.rpoMs };
}

function deriveKey(passphrase, salt) {
  return scryptSync(passphrase, salt, kdf.keyBytes,
    { N: kdf.N, r: kdf.r, p: kdf.p, maxmem: kdf.maxmem });
}

export function sealArchive(passphrase, body, salt = randomBytes(16), iv = randomBytes(12)) {
  passphrasePolicy(passphrase);
  assert.ok(Buffer.isBuffer(body) && body.length > 5 && body.length <= maxDump, 'DUMP_BOUNDS');
  const cipher = createCipheriv('aes-256-gcm', deriveKey(passphrase, salt), iv);
  const ciphertext = Buffer.concat([cipher.update(body), cipher.final()]);
  return Buffer.concat([magic, salt, iv, cipher.getAuthTag(), ciphertext]);
}

export function openArchive(passphrase, archive) {
  passphrasePolicy(passphrase);
  assert.ok(Buffer.isBuffer(archive) && archive.length > magic.length + 16 + 12 + 16, 'ARCHIVE_FORMAT');
  assert.ok(archive.subarray(0, magic.length).equals(magic), 'ARCHIVE_FORMAT');
  let offset = magic.length;
  const salt = archive.subarray(offset, offset += 16);
  const iv = archive.subarray(offset, offset += 12);
  const tag = archive.subarray(offset, offset += 16);
  const decipher = createDecipheriv('aes-256-gcm', deriveKey(passphrase, salt), iv);
  decipher.setAuthTag(tag);
  try {
    return Buffer.concat([decipher.update(archive.subarray(offset)), decipher.final()]);
  } catch {
    throw new Error('ARCHIVE_AUTHENTICATION_FAILED');
  }
}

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
  const result = spawnSync('docker', args, {
    cwd: root, env: environment(), input, windowsHide: true, timeout, maxBuffer: 128 * 1024 * 1024,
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
  assert.ok([source, target, 'postgres'].includes(database), 'Unknown project database');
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
      '--port=5432', `--username=${admin}`, `--dbname=${source}`, '--format=custom'], input);
  } finally {
    input.fill(0);
  }
}

function restore(passwords, body) {
  const input = Buffer.concat([Buffer.from(`${passwords[admin]}\n`), body]);
  try {
    docker(['exec', '-i', '--env', 'PGPASSFILE=/nonexistent-authority-pro-password-file',
      container, 'sh', '-c', shellScript, 'sh', 'pg_restore', '--no-password', '--host=127.0.0.1',
      '--port=5432', `--username=${admin}`, `--dbname=${target}`,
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

function removeArchive(destination, name) {
  const archive = join(destination, name);
  const stat = lstatSync(archive);
  assert.ok(stat.isFile() && !stat.isSymbolicLink(), 'Unsafe archive entry');
  unlinkSync(archive);
  const manifest = `${archive}.json`;
  if (existsSync(manifest)) {
    const manifestStat = lstatSync(manifest);
    assert.ok(manifestStat.isFile() && !manifestStat.isSymbolicLink(), 'Unsafe manifest entry');
    unlinkSync(manifest);
  }
}

function writeArchive(destination, passphrase, body, catalog, flyway) {
  const name = archiveName(new Date(), randomBytes(4).toString('hex'));
  const final = join(destination, name);
  const partial = join(destination, `.${name}.partial`);
  const archive = sealArchive(passphrase, body);
  try {
    writeFileSync(partial, archive, { flag: 'wx' });
    const decoded = openArchive(passphrase, readFileSync(partial));
    assert.equal(sha(decoded), sha(body), 'The sealed archive does not round-trip');
    renameSync(partial, final);
  } catch (error) {
    if (existsSync(partial)) unlinkSync(partial);
    throw error;
  }
  const manifest = {
    version: 1,
    archive: name,
    createdAt: new Date().toISOString(),
    source,
    sourceState: 'main database at V1; dump is read-only',
    cipher: 'aes-256-gcm',
    kdf: { algorithm: kdf.algorithm, N: kdf.N, r: kdf.r, p: kdf.p, keyBytes: kdf.keyBytes },
    bytes: archive.length,
    archiveSha256: sha(archive),
    dumpSha256: sha(body),
    catalog,
    flyway,
    scope: 'manual local test destination; not off-host; no RPO/RTO acceptance',
  };
  writeFileSync(`${final}.json`, `${JSON.stringify(manifest, null, 2)}\n`, { flag: 'wx' });
  return { name, archive, manifest };
}

function readHidden(prompt) {
  if (!process.stdin.isTTY) throw new Error('PASSPHRASE_INTERACTIVE_REQUIRED');
  return new Promise((resolvePromise, rejectPromise) => {
    const stdin = process.stdin;
    process.stdout.write(prompt);
    stdin.setRawMode(true);
    stdin.resume();
    stdin.setEncoding('utf8');
    let value = '';
    const finish = (error, result) => {
      stdin.removeListener('data', onData);
      stdin.setRawMode(false);
      stdin.pause();
      process.stdout.write('\n');
      if (error) rejectPromise(error); else resolvePromise(result);
    };
    const onData = chunk => {
      for (const char of chunk) {
        if (char === '\u0003') return finish(new Error('CANCELLED'));
        if (char === '\r' || char === '\n') return finish(null, value);
        if (char === '\u007f' || char === '\b') { value = value.slice(0, -1); continue; }
        if (char === '\u001b') continue;
        value += char;
      }
    };
    stdin.on('data', onData);
  });
}

async function readConfirmedPassphrase() {
  const first = passphrasePolicy(await readHidden('Archive passphrase: '));
  const second = await readHidden('Confirm passphrase: ');
  assert.equal(second, first, 'PASSPHRASE_MISMATCH');
  return first;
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

async function executeCreate(destination, passphrase) {
  const { state, passwords } = accessLocalEnvironment();
  const record = {
    version: 1,
    id: randomUUID(),
    at: new Date().toISOString(),
    source,
    destination,
    result: 'failed',
    phase: 'preflight',
    startedByTool: false,
    scope: 'manual local test destination; not off-host; no RPO/RTO acceptance',
    retain: RETAIN,
  };
  let started = false;
  let primary;
  const startedAt = Date.now();
  try {
    started = await ensureRunning(state.id);
    record.startedByTool = started;
    record.phase = 'dump';
    let mark = Date.now();
    const body = dump(passwords);
    record.durationsMs = { dump: Date.now() - mark };
    assert.ok(Buffer.isBuffer(body) && body.length > 5 && body.length <= maxDump, 'DUMP_BOUNDS');
    assert.ok(dumpHeaderValid(body), 'The dump is not a bounded PostgreSQL custom archive');
    record.phase = 'fingerprint';
    const catalogLines = psql(passwords, source, catalogSql).split('\n');
    const flywayLines = psql(passwords, source, flywaySql).split('\n').filter(Boolean);
    assert.equal(flywayLines.length, 1, 'The source must record exactly one applied migration');
    const [rank, version, script, success] = flywayLines[0].split('|');
    assert.deepEqual([rank, version, success], ['1', '1', 'true'], 'The source migration history is not V1 success');
    assert.match(script, /^V1__/, 'The source migration history is not V1');
    const catalog = { sha256: fingerprintDigest(catalogLines), entries: catalogLines.length };
    const flyway = { rows: flywayLines.length, history: flywayLines };
    record.dump = { bytes: body.length, sha256: sha(body) };
    record.catalog = catalog;
    record.phase = 'seal';
    mark = Date.now();
    const written = writeArchive(destination, passphrase, body, catalog, flyway);
    body.fill(0);
    record.durationsMs.seal = Date.now() - mark;
    record.archive = { name: written.name, bytes: written.archive.length, sha256: sha(written.archive) };
    record.phase = 'retain';
    const plan = retentionPlan(readdirSync(destination), RETAIN);
    for (const name of plan.removed) removeArchive(destination, name);
    record.retention = { kept: plan.kept.length, removed: plan.removed };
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
      process.stderr.write(`BACKUP_FAILED phase=${record.phase} evidence=${file}\n`);
      if (primary) process.stderr.write(`${String(primary.message).slice(0, 300)}\n`);
      process.exitCode = 1;
    } else {
      process.stdout.write(`BACKUP_OK archive=${record.archive.name} bytes=${record.archive.bytes} `
        + `retained=${record.retention.kept} evidence=${file}\n`);
    }
  }
}

async function executeVerify(archiveInfo, passphrase) {
  const archiveBytes = readFileSync(archiveInfo.path);
  const manifest = validateManifest(
    JSON.parse(readFileSync(archiveInfo.manifestPath, 'utf8')), archiveInfo.name, archiveBytes);
  const plain = openArchive(passphrase, archiveBytes);
  assert.equal(sha(plain), manifest.dumpSha256, 'The archive plaintext differs from its manifest');
  assert.ok(dumpHeaderValid(plain), 'The archive is not a bounded PostgreSQL custom archive');
  const { state, passwords } = accessLocalEnvironment();
  const record = {
    version: 1,
    id: randomUUID(),
    at: new Date().toISOString(),
    source,
    archive: { name: archiveInfo.name, bytes: archiveBytes.length, sha256: manifest.archiveSha256 },
    archiveCreatedAt: manifest.createdAt,
    result: 'failed',
    phase: 'preflight',
    startedByTool: false,
    scope: 'timed restore of a sealed archive into the disposable drill database; local test scope; '
      + 'not off-host; no RPO/RTO acceptance',
  };
  let started = false;
  let created = false;
  let primary;
  const startedAt = Date.now();
  try {
    started = await ensureRunning(state.id);
    record.startedByTool = started;
    record.phase = 'inspect';
    const exists = psql(passwords, 'postgres', `SELECT count(*) FROM pg_database WHERE datname = '${target}';`);
    assert.equal(exists, '0', `${target} already exists; inspect it before any new drill`);
    record.phase = 'create';
    psql(passwords, 'postgres', `CREATE DATABASE ${target} WITH OWNER authority_pro_owner TEMPLATE template0;`, 60000);
    created = true;
    record.phase = 'restore';
    const mark = Date.now();
    restore(passwords, plain);
    record.durationsMs = { restore: Date.now() - mark };
    plain.fill(0);
    record.phase = 'verify';
    const targetCatalog = psql(passwords, target, catalogSql).split('\n');
    const targetFlyway = psql(passwords, target, flywaySql).split('\n').filter(Boolean);
    record.match = {
      catalog: targetCatalog.length === manifest.catalog.entries
        && fingerprintDigest(targetCatalog) === manifest.catalog.sha256,
      flyway: targetFlyway.length === manifest.flyway.rows
        && JSON.stringify(targetFlyway) === JSON.stringify(manifest.flyway.history),
    };
    assert.ok(record.match.catalog, 'The restored catalog differs from the manifest');
    assert.ok(record.match.flyway, 'The restored Flyway history differs from the manifest');
    record.windows = recoveryWindows(manifest.createdAt, new Date());
    record.withinLiteRto = record.durationsMs.restore <= LITE.rtoMs;
    record.result = 'passed';
    record.phase = 'done';
  } catch (error) {
    primary = error;
  } finally {
    const cleanup = [];
    if (created) {
      try {
        psql(passwords, 'postgres', `DROP DATABASE IF EXISTS ${target} WITH (FORCE);`, 60000);
      } catch {
        cleanup.push('target database retained');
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
      process.stderr.write(`BACKUP_VERIFY_FAILED phase=${record.phase} evidence=${file}\n`);
      if (primary) process.stderr.write(`${String(primary.message).slice(0, 300)}\n`);
      process.exitCode = 1;
    } else {
      process.stdout.write(`BACKUP_VERIFY_OK restoreMs=${record.durationsMs.restore} `
        + `withinRto=${record.withinLiteRto} withinRpo=${record.windows.withinRpo} evidence=${file}\n`);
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
      if (parsed.command === 'create') {
        const destination = validateDestination(parsed.destination);
        const passphrase = await readConfirmedPassphrase();
        await executeCreate(destination, passphrase);
      } else {
        const archiveInfo = validateArchive(parsed.archive);
        const passphrase = passphrasePolicy(await readHidden('Archive passphrase: '));
        await executeVerify(archiveInfo, passphrase);
      }
    } catch (error) {
      process.stderr.write(`BACKUP_REFUSED ${String(error.message).slice(0, 200)}\n`);
      process.exitCode = 2;
    }
  }
}
