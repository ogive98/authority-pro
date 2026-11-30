import assert from 'node:assert/strict';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { test } from 'node:test';
import {
  archiveName, openArchive, parseArguments, passphrasePolicy, RETAIN, retentionPlan, sealArchive,
  validateDestination,
} from './backup-run.mjs';

const repository = process.cwd();
const body = Buffer.concat([Buffer.from('PGDMP', 'ascii'), Buffer.alloc(64, 7)]);
const passphrase = 'correct horse battery staple';

function temporaryDirectory() {
  const directory = mkdtempSync(join(tmpdir(), 'authority-backup-'));
  return { directory, dispose: () => rmSync(directory, { recursive: true, force: true }) };
}

test('the backup runs only through an explicit create command with one destination', () => {
  assert.deepEqual(parseArguments(['create', '--destination', 'D:\\authority-backups']),
    { command: 'create', destination: 'D:\\authority-backups' });
  assert.throws(() => parseArguments([]), /create --destination/);
  assert.throws(() => parseArguments(['restore', '--destination', 'D:\\x']), /create --destination/);
  assert.throws(() => parseArguments(['create']), /destination is required/);
  assert.throws(() => parseArguments(['create', '--destination', 'D:\\x', '--keep', '3']),
    /Unexpected backup argument/);
  assert.throws(() => parseArguments(['create', '--destination', 'D:\\x', '--destination', 'D:\\y']),
    /given once/);
});

test('the destination must be an existing absolute directory outside the repository', t => {
  const { directory, dispose } = temporaryDirectory();
  t.after(dispose);
  assert.equal(validateDestination(directory, repository), resolve(directory));
  assert.throws(() => validateDestination('backups', repository), /NOT_ABSOLUTE/);
  assert.throws(() => validateDestination(join(repository, 'tmp'), repository), /INSIDE_REPOSITORY/);
  assert.throws(() => validateDestination(join(directory, 'missing'), repository), /MISSING/);
  const file = join(directory, 'archive.txt');
  writeFileSync(file, 'not a directory');
  assert.throws(() => validateDestination(file, repository), /NOT_A_DIRECTORY/);
});

test('passphrases are bounded and never empty or multi-line', () => {
  assert.equal(passphrasePolicy(passphrase), passphrase);
  assert.throws(() => passphrasePolicy('short'), /PASSPHRASE_LENGTH/);
  assert.throws(() => passphrasePolicy('                '), /PASSPHRASE_INVALID/);
  assert.throws(() => passphrasePolicy('a'.repeat(20) + '\n'), /PASSPHRASE_INVALID/);
});

test('archive names are timestamped, pattern-bound and collision-free', () => {
  const name = archiveName(new Date(Date.UTC(2026, 10, 30, 9, 15, 0)), '0a1b2c3d');
  assert.equal(name, 'authority_pro-v1-20261130T091500Z-0a1b2c3d.dump.apb');
  assert.throws(() => archiveName(new Date(Date.UTC(2026, 10, 30)), 'NOT-HEX'), /ARCHIVE_ID_INVALID/);
  assert.throws(() => archiveName(new Date('invalid'), '0a1b2c3d'), /ARCHIVE_DATE_INVALID/);
});

test('the sealed archive round-trips only with the right passphrase', () => {
  const archive = sealArchive(passphrase, body);
  assert.ok(archive.subarray(0, 6).toString('ascii') === 'APBK1\n');
  assert.deepEqual(openArchive(passphrase, archive), body);
  assert.throws(() => openArchive('wrong horse battery staple', archive), /ARCHIVE_AUTHENTICATION_FAILED/);
  const tampered = Buffer.from(archive);
  tampered[tampered.length - 1] ^= 0xff;
  assert.throws(() => openArchive(passphrase, tampered), /ARCHIVE_AUTHENTICATION_FAILED/);
  const truncated = Buffer.from(archive);
  truncated.write('XXXXXX', 0, 'ascii');
  assert.throws(() => openArchive(passphrase, truncated), /ARCHIVE_FORMAT/);
});

test('retention keeps the newest archives and ignores foreign files', () => {
  const names = Array.from({ length: 33 }, (_, index) => archiveName(
    new Date(Date.UTC(2026, 10, 1 + index)), index.toString(16).padStart(8, '0')));
  const foreign = ['README.txt', 'other-project.dump', `${names[0]}.json`, 'authority_pro-v2-20260101T000000Z-00000000.dump.apb'];
  const plan = retentionPlan([...names, ...foreign], RETAIN);
  assert.equal(plan.kept.length, 30);
  assert.equal(plan.removed.length, 3);
  assert.equal(plan.kept[0], names[32]);
  assert.deepEqual(plan.removed.sort(), [names[0], names[1], names[2]].sort());
  assert.throws(() => retentionPlan(names, 0), /RETENTION_INVALID/);
  assert.throws(() => retentionPlan(names, 1.5), /RETENTION_INVALID/);
});
