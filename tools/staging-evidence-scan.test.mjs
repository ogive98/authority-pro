import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import {
  mkdirSync,
  mkdtempSync,
  rmSync,
  symlinkSync,
  writeFileSync,
} from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';
import {
  parseArguments,
  readSecretFile,
  scanTargets,
} from './staging-evidence-scan.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const tool = join(root, 'tools', 'staging-evidence-scan.mjs');
const secret = 'synthetic-scan-fixture-value-0123456789';

function workspace(t) {
  const directory = mkdtempSync(join(tmpdir(), 'authority-pro-scan-'));
  t.after(() => rmSync(directory, { recursive: true, force: true }));
  return directory;
}

function secretFile(directory, bytes = `${secret}\n`) {
  const path = join(directory, 'secret.fixture');
  writeFileSync(path, bytes);
  return path;
}

test('parses one secret file and one or more targets only', () => {
  assert.deepEqual(
    parseArguments(['--secret-file', '/abs/secret', '--target', '/abs/a', '--target', '/abs/b']),
    { secretFile: '/abs/secret', targets: ['/abs/a', '/abs/b'] });
  for (const args of [
    [],
    ['--secret-file'],
    ['--target', '/abs/a'],
    ['--secret-file', '/abs/a'],
    ['--secret-file', '/abs/a', '--secret-file', '/abs/b', '--target', '/abs/c'],
    ['--secret-file', '/abs/a', '--target'],
    ['--secret-file', '/abs/a', '--target', '/abs/c', '--verbose'],
    ['prepare'],
  ]) {
    assert.throws(() => parseArguments(args), /STAGING_SCAN_ARGUMENTS_INVALID/);
  }
});

test('accepts only bounded regular non-symlink absolute UTF-8 credential files', (t) => {
  const directory = workspace(t);
  const lf = secretFile(directory, `${secret}\n`);
  assert.equal(readSecretFile(lf).toString('utf8'), secret);
  const crlf = join(directory, 'crlf.fixture');
  writeFileSync(crlf, Buffer.from(`${secret}\r\n`, 'utf8'));
  assert.equal(readSecretFile(crlf).toString('utf8'), secret);
  for (const invalid of [
    join(directory, 'relative.fixture'),
    '',
    join(directory, 'missing.fixture'),
  ]) {
    assert.throws(() => readSecretFile(invalid), /STAGING_SCAN_SECRET_FILE_INVALID/);
  }
  writeFileSync(join(directory, 'empty.fixture'), '');
  writeFileSync(join(directory, 'newline.fixture'), '\n');
  writeFileSync(join(directory, 'embedded.fixture'), 'abc\ndef\n');
  writeFileSync(join(directory, 'nul.fixture'), Buffer.from([0x61, 0x00, 0x62]));
  writeFileSync(join(directory, 'utf8.fixture'), Buffer.from([0xff, 0xfe, 0x61]));
  writeFileSync(join(directory, 'oversize.fixture'), 'a'.repeat(4097));
  for (const name of [
    'empty.fixture',
    'newline.fixture',
    'embedded.fixture',
    'nul.fixture',
    'utf8.fixture',
    'oversize.fixture',
  ]) {
    assert.throws(
      () => readSecretFile(join(directory, name)),
      /STAGING_SCAN_SECRET_FILE_INVALID/,
      name);
  }
  const link = join(directory, 'link.fixture');
  try {
    symlinkSync(lf, link);
    assert.throws(() => readSecretFile(link), /STAGING_SCAN_SECRET_FILE_INVALID/);
  } catch (error) {
    if (error.code !== 'EPERM' && error.code !== 'EACCES' && error.code !== 'ENOSYS') throw error;
  }
});

test('detects the secret across chunk boundaries and reports only aggregate results', (t) => {
  const directory = workspace(t);
  const value = Buffer.from(secret, 'utf8');
  const clean = join(directory, 'clean.log');
  writeFileSync(clean, 'no credential material here\n'.repeat(20));
  const boundary = join(directory, 'boundary.log');
  writeFileSync(boundary, Buffer.concat([
    Buffer.alloc(70 * 1024, 0x61),
    value,
    Buffer.from('\ntrailing\n'),
  ]));
  const missing = scanTargets([clean], value);
  assert.deepEqual(missing, { result: 'NOT_FOUND', scanned: 1, skipped: 0 });
  const found = scanTargets([clean, boundary], value);
  assert.deepEqual(found, { result: 'FOUND', scanned: 2, skipped: 0 });
  assert.throws(() => scanTargets([join(directory, 'missing.log')], value), /STAGING_SCAN_TARGET_INVALID/);
  assert.throws(() => scanTargets([], value), /STAGING_SCAN_ARGUMENTS_INVALID/);
  assert.throws(() => scanTargets([clean], Buffer.alloc(0)), /STAGING_SCAN_SECRET_FILE_INVALID/);
});

test('scans directories recursively and skips symlinks', (t) => {
  const directory = workspace(t);
  const nested = join(directory, 'evidence', 'nested');
  mkdirSync(nested, { recursive: true });
  writeFileSync(join(nested, 'summary.json'), '{"result":"ok"}\n');
  writeFileSync(join(directory, 'evidence', 'report.txt'), 'non-secret summary\n');
  const value = Buffer.from(secret, 'utf8');
  assert.deepEqual(scanTargets([join(directory, 'evidence')], value), {
    result: 'NOT_FOUND', scanned: 2, skipped: 0,
  });
  const link = join(directory, 'evidence', 'linked.log');
  try {
    symlinkSync(join(directory, 'outside.log'), link);
  } catch (error) {
    if (error.code !== 'EPERM' && error.code !== 'EACCES' && error.code !== 'ENOSYS') throw error;
    return;
  }
  const skipped = scanTargets([join(directory, 'evidence')], value);
  assert.deepEqual(skipped, { result: 'NOT_FOUND', scanned: 2, skipped: 1 });
  const linkedDirectory = join(directory, 'linked-dir');
  try {
    symlinkSync(join(directory, 'evidence'), linkedDirectory, 'dir');
  } catch (error) {
    if (error.code === 'EPERM' || error.code === 'EACCES' || error.code === 'ENOSYS') return;
    throw error;
  }
  assert.throws(() => scanTargets([linkedDirectory], value), /STAGING_SCAN_TARGET_INVALID/);
});

test('command line reports FOUND or NOT_FOUND without echoing the secret or path', (t) => {
  const directory = workspace(t);
  const credential = secretFile(directory);
  const target = join(directory, 'evidence.log');
  writeFileSync(target, 'clean evidence\n');
  const run = args => spawnSync(process.execPath, [tool, ...args], { encoding: 'utf8' });
  const clean = run(['--secret-file', credential, '--target', target]);
  assert.equal(clean.status, 0, clean.stderr);
  assert.match(clean.stdout, /STAGING_SECRET_SCAN RESULT=NOT_FOUND scanned_files=1 skipped_files=0/);
  assert.ok(!clean.stdout.includes(secret) && !clean.stdout.includes(directory) && !clean.stderr.includes(secret));
  writeFileSync(target, `prefix ${secret} suffix\n`);
  const found = run(['--secret-file', credential, '--target', target]);
  assert.equal(found.status, 1, found.stderr);
  assert.match(found.stdout, /STAGING_SECRET_SCAN RESULT=FOUND scanned_files=1 skipped_files=0/);
  assert.ok(!found.stdout.includes(secret) && !found.stdout.includes(directory));
  const relative = run(['--secret-file', 'secret.fixture', '--target', target]);
  assert.equal(relative.status, 2);
  assert.match(relative.stderr, /STAGING_SECRET_SCAN_REFUSED STAGING_SCAN_SECRET_FILE_INVALID/);
  assert.ok(!relative.stdout.includes(secret) && !relative.stderr.includes(secret));
  const badTarget = run(['--secret-file', credential, '--target', join(directory, 'absent')]);
  assert.equal(badTarget.status, 2);
  assert.match(badTarget.stderr, /STAGING_SECRET_SCAN_REFUSED STAGING_SCAN_TARGET_INVALID/);
  assert.ok(!badTarget.stdout.includes(secret) && !badTarget.stderr.includes(secret));
});
