import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import {
  createCipheriv, createDecipheriv, createHash, randomBytes, randomUUID, scryptSync,
} from 'node:crypto';
import {
  existsSync, lstatSync, mkdirSync, readFileSync, readdirSync, renameSync, unlinkSync, writeFileSync,
} from 'node:fs';
import { dirname, isAbsolute, join, resolve, sep } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { accessLocalEnvironment } from './local-environment.mjs';
import { dumpHeaderValid } from './restore-drill.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const evidenceDirectory = join(root, 'tmp', 'backup-run');
const container = 'authority-pro-postgres';
const admin = 'authority_pro_operator';
const source = 'authority_pro';
const magic = Buffer.from('APBK1\n', 'ascii');
const kdf = { algorithm: 'scrypt', N: 32768, r: 8, p: 1, keyBytes: 32, maxmem: 64 * 1024 * 1024 };
const namePattern = /^authority_pro-v1-(\d{8}T\d{6}Z)-([0-9a-f]{8})\.dump\.apb$/;
const maxDump = 64 * 1024 * 1024;
const sha = value => createHash('sha256').update(value).digest('hex');

export const RETAIN = 30;
export const SOURCE = source;

export function parseArguments(args) {
  assert.ok(Array.isArray(args) && args[0] === 'create',
    'The backup runs only as: node tools/backup-run.mjs create --destination <absolute-directory>');
  let destination;
  for (let index = 1; index < args.length; index += 2) {
    assert.equal(args[index], '--destination', `Unexpected backup argument ${String(args[index]).slice(0, 40)}`);
    assert.ok(destination === undefined, 'The destination is given once');
    destination = args[index + 1];
    assert.ok(destination !== undefined, 'The destination is required');
  }
  assert.ok(destination !== undefined, 'The destination is required');
  return { command: 'create', destination };
}

export function validateDestination(value, repositoryRoot = root) {
  assert.equal(typeof value, 'string', 'DESTINATION_REQUIRED');
  assert.ok(value.length > 0 && value.length <= 1024 && isAbsolute(value), 'DESTINATION_NOT_ABSOLUTE');
  assert.ok(!/[\r\n\0]/.test(value), 'DESTINATION_INVALID');
  const resolved = resolve(value);
  const repository = resolve(repositoryRoot);
  assert.ok(resolved !== repository && !resolved.startsWith(repository + sep), 'DESTINATION_INSIDE_REPOSITORY');
  assert.ok(existsSync(resolved), 'DESTINATION_MISSING');
  const stat = lstatSync(resolved);
  assert.ok(stat.isDirectory() && !stat.isSymbolicLink(), 'DESTINATION_NOT_A_DIRECTORY');
  return resolved;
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

function docker(args, input, timeout = 120000) {
  const result = spawnSync('docker', args, { input, timeout, maxBuffer: 128 * 1024 * 1024, windowsHide: true });
  if (result.error) throw result.error;
  assert.equal(result.status, 0, `docker ${args[0]} failed`);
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

function dump(passwords) {
  const input = Buffer.from(`${passwords[admin]}\n`);
  try {
    return docker(['exec', '-i', '--env', 'PGPASSFILE=/nonexistent-authority-pro-password-file',
      container, 'sh', '-c', shellScript, 'sh', 'pg_dump', '--no-password', '--host=127.0.0.1',
      '--port=5432', `--username=${admin}`, `--dbname=${source}`, '--format=custom'], input,
    120000);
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

function writeArchive(destination, passphrase, body) {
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

async function execute(destination, passphrase) {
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
    record.dump = { bytes: body.length, sha256: sha(body) };
    record.phase = 'seal';
    mark = Date.now();
    const written = writeArchive(destination, passphrase, body);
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
    const cleanup = [];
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
      process.stderr.write(`BACKUP_FAILED phase=${record.phase} evidence=${file}\n`);
      if (primary) process.stderr.write(`${String(primary.message).slice(0, 300)}\n`);
      process.exitCode = 1;
    } else {
      process.stdout.write(`BACKUP_OK archive=${record.archive.name} bytes=${record.archive.bytes} `
        + `retained=${record.retention.kept} evidence=${file}\n`);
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
      const { destination } = parseArguments(process.argv.slice(2));
      const resolved = validateDestination(destination);
      const passphrase = await readConfirmedPassphrase();
      await execute(resolved, passphrase);
    } catch (error) {
      process.stderr.write(`BACKUP_REFUSED ${String(error.message).slice(0, 200)}\n`);
      process.exitCode = 2;
    }
  }
}
