import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { test } from 'node:test';
import {
  archiveName, LITE, openArchive, parseArguments, passphrasePolicy, RETAIN, recoveryWindows, retentionPlan,
  sealArchive, validateArchive, validateDestination, validateManifest,
} from './backup-run.mjs';

const repository = process.cwd();
const body = Buffer.concat([Buffer.from('PGDMP', 'ascii'), Buffer.alloc(64, 7)]);
const passphrase = 'correct horse battery staple';
const sha = value => createHash('sha256').update(value).digest('hex');

function temporaryDirectory() {
  const directory = mkdtempSync(join(tmpdir(), 'authority-backup-'));
  return { directory, dispose: () => rmSync(directory, { recursive: true, force: true }) };
}

function manifestFor(name, archive) {
  return {
    version: 1,
    archive: name,
    createdAt: '2026-11-30T09:15:00.000Z',
    source: 'authority_pro',
    cipher: 'aes-256-gcm',
    bytes: archive.length,
    archiveSha256: sha(archive),
    dumpSha256: 'a'.repeat(64),
    catalog: { sha256: 'b'.repeat(64), entries: 18 },
    flyway: { rows: 1, history: ['1|1|V1__baseline.sql|true'] },
  };
}

test('the tool runs only through an explicit create or verify command', () => {
  assert.deepEqual(parseArguments(['create', '--destination', 'D:\\authority-backups']),
    { command: 'create', destination: 'D:\\authority-backups' });
  assert.deepEqual(parseArguments(['verify', '--archive', 'D:\\backups\\a.dump.apb']),
    { command: 'verify', archive: 'D:\\backups\\a.dump.apb' });
  assert.throws(() => parseArguments([]), /create --destination/);
  assert.throws(() => parseArguments(['restore', '--destination', 'D:\\x']), /create --destination/);
  assert.throws(() => parseArguments(['create']), /destination is required/);
  assert.throws(() => parseArguments(['verify']), /archive is required/);
  assert.throws(() => parseArguments(['verify', '--destination', 'D:\\x']), /Unexpected backup argument/);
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

test('an archive is verifiable only with its pattern name, manifest and outside location', t => {
  const { directory, dispose } = temporaryDirectory();
  t.after(dispose);
  const name = archiveName(new Date(Date.UTC(2026, 10, 30, 9, 15, 0)), 'abcdef12');
  const file = join(directory, name);
  writeFileSync(file, body);
  writeFileSync(`${file}.json`, '{}');
  const info = validateArchive(file, repository);
  assert.deepEqual(info, { path: resolve(file), name, manifestPath: `${resolve(file)}.json` });
  assert.throws(() => validateArchive('relative.dump.apb', repository), /NOT_ABSOLUTE/);
  assert.throws(() => validateArchive(join(repository, 'tmp', name), repository), /INSIDE_REPOSITORY/);
  assert.throws(() => validateArchive(join(directory, 'other.dump.apb'), repository), /MISSING/);
  const badName = join(directory, 'authority_pro-v2-20260101T000000Z-00000000.dump.apb');
  writeFileSync(badName, body);
  assert.throws(() => validateArchive(badName, repository), /NAME_INVALID/);
  const orphan = join(directory, archiveName(new Date(Date.UTC(2026, 10, 1)), 'deadbeef'));
  writeFileSync(orphan, body);
  assert.throws(() => validateArchive(orphan, repository), /MANIFEST_MISSING/);
});

test('the manifest binds the archive bytes, identity and recorded fingerprints', () => {
  const name = archiveName(new Date(Date.UTC(2026, 10, 30, 9, 15, 0)), 'abcdef12');
  const manifest = manifestFor(name, body);
  assert.equal(validateManifest(manifest, name, body), manifest);
  assert.throws(() => validateManifest(manifest, name, Buffer.concat([body, Buffer.alloc(1)])), /MANIFEST_BYTES/);
  assert.throws(() => validateManifest({ ...manifest, archive: 'other' }, name, body), /MANIFEST_NAME/);
  assert.throws(() => validateManifest({ ...manifest, cipher: 'none' }, name, body), /MANIFEST_CIPHER/);
  assert.throws(() => validateManifest({ ...manifest, catalog: { sha256: 'x', entries: 1 } }, name, body),
    /MANIFEST_CATALOG/);
  assert.throws(() => validateManifest({ ...manifest, createdAt: 'not-a-date' }, name, body), /MANIFEST_DATE/);
});

test('recovery windows compare the archive age to the approved Lite RPO', () => {
  const now = new Date('2026-11-30T12:00:00.000Z');
  assert.equal(recoveryWindows('2026-11-30T10:00:00.000Z', now).withinRpo, true);
  assert.equal(recoveryWindows('2026-11-29T10:00:00.000Z', now).withinRpo, false);
  assert.equal(recoveryWindows('2026-11-30T13:00:00.000Z', now).ageMs, 0);
  assert.equal(LITE.rtoMs, 4 * 60 * 60 * 1000);
  assert.throws(() => recoveryWindows('not-a-date', now), /MANIFEST_DATE/);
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
