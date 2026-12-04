import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { test } from 'node:test';
import {
  archiveName, DEMO_SOURCE, demoPassphraseFromEnv, LITE, openArchive, parseArguments,
  passphrasePolicy, RETAIN, recoveryWindows, retentionPlan, sealArchive, sourceKindOf,
  validateArchive, validateDestination, validateManifest, validateSourceHistory,
} from './backup-run.mjs';

const repository = process.cwd();
const body = Buffer.concat([Buffer.from('PGDMP', 'ascii'), Buffer.alloc(64, 7)]);
const passphrase = 'correct horse battery staple';
const sha = value => createHash('sha256').update(value).digest('hex');

function temporaryDirectory() {
  const directory = mkdtempSync(join(tmpdir(), 'authority-backup-'));
  return { directory, dispose: () => rmSync(directory, { recursive: true, force: true }) };
}

function manifestFor(name, archive, kind = 'main') {
  return {
    version: 2,
    archive: name,
    createdAt: '2026-11-30T09:15:00.000Z',
    source: kind === 'main' ? 'authority_pro' : DEMO_SOURCE,
    sourceKind: kind === 'main' ? 'main' : 'synthetic-demo',
    acceptanceEvidence: kind === 'main',
    cipher: 'aes-256-gcm',
    bytes: archive.length,
    archiveSha256: sha(archive),
    dumpSha256: 'a'.repeat(64),
    catalog: { sha256: 'b'.repeat(64), entries: 18 },
    flyway: kind === 'main'
      ? { rows: 1, history: ['1|1|V1__baseline.sql|true'] }
      : { rows: 5, history: ['1|1|V1__x.sql|true', '2|2|V2__x.sql|true', '3|3|V3__x.sql|true',
        '4|4|V4__x.sql|true', '5|5|V5__x.sql|true'] },
  };
}

test('the tool runs only through an explicit create or verify command', () => {
  assert.deepEqual(parseArguments(['create', '--destination', 'D:\\authority-backups']),
    { command: 'create', destination: 'D:\\authority-backups', source: 'main' });
  assert.deepEqual(parseArguments(['create', '--destination', 'D:\\authority-backups', '--source', 'demo']),
    { command: 'create', destination: 'D:\\authority-backups', source: 'demo' });
  assert.deepEqual(parseArguments(['create', '--source', 'demo', '--destination', 'D:\\authority-backups']),
    { command: 'create', destination: 'D:\\authority-backups', source: 'demo' });
  assert.deepEqual(parseArguments(['verify', '--archive', 'D:\\backups\\a.dump.apb']),
    { command: 'verify', archive: 'D:\\backups\\a.dump.apb' });
  assert.throws(() => parseArguments([]), /create --destination/);
  assert.throws(() => parseArguments(['restore', '--destination', 'D:\\x']), /create --destination/);
  assert.throws(() => parseArguments(['create']), /destination is required/);
  assert.throws(() => parseArguments(['verify']), /archive is required/);
  assert.throws(() => parseArguments(['verify', '--destination', 'D:\\x']), /Unexpected backup argument/);
  assert.throws(() => parseArguments(['verify', '--archive', 'D:\\x', '--source', 'demo']),
    /Unexpected backup argument/);
  assert.throws(() => parseArguments(['create', '--destination', 'D:\\x', '--keep', '3']),
    /Unexpected backup argument/);
  assert.throws(() => parseArguments(['create', '--destination', 'D:\\x', '--source', 'other']),
    /source is main or demo/);
  assert.throws(() => parseArguments(['create', '--destination', 'D:\\x', '--source']),
    /source is required/);
  assert.throws(() => parseArguments(['create', '--destination', 'D:\\x', '--destination', 'D:\\y']),
    /given once/);
  assert.throws(() => parseArguments(['create', '--destination', 'D:\\x', '--source', 'demo', '--source', 'main']),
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
  assert.deepEqual(info, { path: resolve(file), name, manifestPath: `${resolve(file)}.json`, kind: 'main' });
  const demoName = archiveName(new Date(Date.UTC(2026, 10, 30, 9, 15, 0)), 'abcdef12', 'demo');
  const demoFile = join(directory, demoName);
  writeFileSync(demoFile, body);
  writeFileSync(`${demoFile}.json`, '{}');
  assert.equal(validateArchive(demoFile, repository).kind, 'demo');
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
  assert.throws(() => validateManifest({ ...manifest, version: 1 }, name, body), /MANIFEST_VERSION/);
});

test('an audit anchor block is validated when the manifest carries one', () => {
  const name = archiveName(new Date(Date.UTC(2026, 10, 30, 9, 15, 0)), 'abcdef12');
  const manifest = manifestFor(name, body);
  const audit = {
    algorithm: 'sha256', digest: 'c'.repeat(64), rowCount: 0,
    windowStart: '1970-01-01T00:00:00.000Z', windowEnd: '2026-11-30T09:15:00.000Z',
  };
  assert.equal(validateManifest({ ...manifest, audit }, name, body).audit.digest, audit.digest);
  assert.throws(() => validateManifest({ ...manifest, audit: { ...audit, digest: 'xyz' } }, name, body),
    /MANIFEST_AUDIT_DIGEST/);
  assert.throws(() => validateManifest({ ...manifest, audit: { ...audit, algorithm: 'sha1' } }, name, body),
    /MANIFEST_AUDIT_ALGORITHM/);
  assert.throws(() => validateManifest({ ...manifest, audit: { ...audit, rowCount: -1 } }, name, body),
    /MANIFEST_AUDIT_ROWS/);
  assert.throws(() => validateManifest({ ...manifest, audit: { ...audit, windowEnd: audit.windowStart } },
    name, body), /MANIFEST_AUDIT_WINDOW/);
});

test('a synthetic demo archive can never pass as main acceptance evidence', () => {
  const demoName = archiveName(new Date(Date.UTC(2026, 10, 30, 9, 15, 0)), 'abcdef12', 'demo');
  const demo = manifestFor(demoName, body, 'demo');
  assert.equal(sourceKindOf(demoName), 'demo');
  assert.equal(validateManifest(demo, demoName, body).sourceKind, 'synthetic-demo');
  assert.throws(() => validateManifest({ ...demo, acceptanceEvidence: true }, demoName, body),
    /MANIFEST_ACCEPTANCE/);
  assert.throws(() => validateManifest({ ...demo, sourceKind: 'main' }, demoName, body),
    /MANIFEST_SOURCE_KIND/);
  assert.throws(() => validateManifest({ ...demo, source: 'authority_pro' }, demoName, body),
    /MANIFEST_SOURCE/);
  const mainName = archiveName(new Date(Date.UTC(2026, 10, 30, 9, 15, 0)), 'abcdef12');
  const main = manifestFor(mainName, body);
  assert.throws(() => validateManifest({ ...main, sourceKind: 'synthetic-demo', source: DEMO_SOURCE }, mainName, body),
    /MANIFEST_SOURCE_KIND/);
  assert.throws(() => validateManifest({ ...main, acceptanceEvidence: false }, mainName, body),
    /MANIFEST_ACCEPTANCE/);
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
  const demo = archiveName(new Date(Date.UTC(2026, 10, 30, 9, 15, 0)), '0a1b2c3d', 'demo');
  assert.equal(demo, 'authority_pro-demo-v7-20261130T091500Z-0a1b2c3d.dump.apb');
  assert.equal(sourceKindOf(name), 'main');
  assert.equal(sourceKindOf(demo), 'demo');
  assert.equal(sourceKindOf('authority_pro-v5-20261130T091500Z-0a1b2c3d.dump.apb'), undefined);
  assert.throws(() => archiveName(new Date(Date.UTC(2026, 10, 30)), 'NOT-HEX'), /ARCHIVE_ID_INVALID/);
  assert.throws(() => archiveName(new Date('invalid'), '0a1b2c3d'), /ARCHIVE_DATE_INVALID/);
  assert.throws(() => archiveName(new Date(Date.UTC(2026, 10, 30)), '0a1b2c3d', 'other'), /ARCHIVE_KIND_INVALID/);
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

test('the demo source accepts any contiguous released migration history', () => {
  const demo = (count) => Array.from({ length: count }, (_, index) =>
    `${index + 1}|${index + 1}|V${index + 1}__m${index + 1}.sql|true`);
  assert.deepEqual(validateSourceHistory('demo', demo(9)), ['1', '2', '3', '4', '5', '6', '7', '8', '9']);
  assert.equal(validateSourceHistory('demo', demo(5)).length, 5);
  assert.throws(() => validateSourceHistory('demo', []), /at least one/);
  assert.throws(() => validateSourceHistory('demo', ['1|1|V1__x.sql|true', '2|3|V3__x.sql|true']),
    /unexpected version/);
  assert.throws(() => validateSourceHistory('demo', ['2|1|V1__x.sql|true']), /not ordered/);
  assert.throws(() => validateSourceHistory('demo', ['1|1|V9__x.sql|true']), /unexpected script/);
  assert.throws(() => validateSourceHistory('demo', ['1|1|V1__x.sql|false']), /not recorded successful/);
  assert.deepEqual(validateSourceHistory('main', ['1|1|V1__baseline.sql|true']), ['1']);
  assert.throws(() => validateSourceHistory('main', ['1|1|V1__x.sql|true', '2|2|V2__x.sql|true']),
    /exactly 1 applied migration/);
  assert.throws(() => validateSourceHistory('other', []), /main or demo/);
});

test('only a demo run may read its passphrase from the demo environment variable', () => {
  const value = 'demo-only-passphrase-0123456789';
  assert.equal(demoPassphraseFromEnv('demo', { AUTHORITY_PRO_DEMO_PASSPHRASE: value }), value);
  assert.throws(() => demoPassphraseFromEnv('main', { AUTHORITY_PRO_DEMO_PASSPHRASE: value }),
    /PASSPHRASE_INTERACTIVE_REQUIRED/);
  assert.throws(() => demoPassphraseFromEnv('demo', {}), /PASSPHRASE_REQUIRED/);
  assert.throws(() => demoPassphraseFromEnv('demo', { AUTHORITY_PRO_DEMO_PASSPHRASE: 'short' }),
    /PASSPHRASE_LENGTH/);
  assert.throws(() => demoPassphraseFromEnv('demo', { AUTHORITY_PRO_DEMO_PASSPHRASE: `${value}\n` }),
    /PASSPHRASE_INVALID/);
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
  assert.throws(() => retentionPlan(names, RETAIN, 'other'), /RETENTION_KIND_INVALID/);
});

test('demo and main archives are retained independently and never cross-pruned', () => {
  const mains = Array.from({ length: 31 }, (_, index) => archiveName(
    new Date(Date.UTC(2026, 10, 1 + index)), index.toString(16).padStart(8, '0')));
  const demos = Array.from({ length: 2 }, (_, index) => archiveName(
    new Date(Date.UTC(2026, 10, 1 + index)), (16 + index).toString(16).padStart(8, '0'), 'demo'));
  const plan = retentionPlan([...mains, ...demos], RETAIN, 'main');
  assert.equal(plan.removed.length, 1);
  assert.equal(plan.removed[0], mains[0]);
  assert.ok(plan.kept.every(name => sourceKindOf(name) === 'main'));
  const demoPlan = retentionPlan([...mains, ...demos], RETAIN, 'demo');
  assert.equal(demoPlan.removed.length, 0);
  assert.deepEqual(demoPlan.kept.sort(), demos.sort());
});
