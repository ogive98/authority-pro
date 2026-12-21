import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { createHash, generateKeyPairSync } from 'node:crypto';
import { mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import {
  ANCHOR_FIELDS, ANCHOR_STATUSES, ANCHORS_RELATIVE_PATH, ANCHORS_ROOT_FIELDS, ANCHORS_VERSION,
  SHARED_CODES, SIGNATURE_ALGORITHM, TRUST_LEVELS, main, parseArguments, validateAnchorsFile,
  validateAnchorsFilePath, validateTrustAnchors,
} from './release-trust-anchors.mjs';

const REPO_ROOT = resolve(fileURLToPath(new URL('..', import.meta.url)));
const TOOL = join(REPO_ROOT, 'tools', 'release-trust-anchors.mjs');
const PLATFORM_FILE = join(REPO_ROOT, 'release', 'trust-anchors.json');
const FIXTURES = join(REPO_ROOT, 'backend', 'src', 'test', 'resources', 'authority-pro', 'trust-anchor-fixtures');
const VECTORS = join(REPO_ROOT, 'backend', 'src', 'test', 'resources', 'authority-pro', 'release-provenance-vectors');

const FIRST_PARTY_KEY_ID = '7b79ec37c651524640126e11c5db2bc79800682744ffed17b871e265f93c7403';
const FIRST_PARTY_PUBLIC_KEY = 'MCowBQYDK2VwAyEAjd1+719iHVl2M1KrcgYZ+8/xu2ZeRngzBl6JXA+2kI8=';
const APPROVED_KEY_ID = 'b23fa47cf16093f276bcbd04f6cc7b67cea58ec9f910ccd11b4308d74545ce83';
const APPROVED_PUBLIC_KEY = 'MCowBQYDK2VwAyEAKdW1V59l85oJIyVTQ9CrdcFcsfiHSqdVH3o892YZErQ=';

function refuses(fn, code) {
  assert.throws(fn, (error) => error instanceof Error && error.message === code, `expected ${code}`);
}

function anchor(patch = {}) {
  return {
    keyId: FIRST_PARTY_KEY_ID,
    algorithm: SIGNATURE_ALGORITHM,
    publicKey: FIRST_PARTY_PUBLIC_KEY,
    trustLevel: 'platform-first-party',
    status: 'active',
    notBefore: '2026-01-01T00:00:00Z',
    notAfter: null,
    ...patch,
  };
}

function documentWith(...anchors) {
  return { trustAnchorsVersion: ANCHORS_VERSION, anchors };
}

function ephemeralAnchor(patch = {}) {
  const pair = generateKeyPairSync('ed25519');
  const der = pair.publicKey.export({ type: 'spki', format: 'der' });
  return anchor({
    keyId: createHash('sha256').update(der).digest('hex'),
    publicKey: der.toString('base64'),
    ...patch,
  });
}

function p256Anchor() {
  const pair = generateKeyPairSync('ec', { namedCurve: 'P-256' });
  const der = pair.publicKey.export({ type: 'spki', format: 'der' });
  return anchor({
    keyId: createHash('sha256').update(der).digest('hex'),
    publicKey: der.toString('base64'),
  });
}

test('P2 — the platform anchor file is versioned, empty and carries no private material', () => {
  const raw = readFileSync(PLATFORM_FILE, 'utf8');
  assert.equal(raw.includes('PRIVATE KEY'), false);
  assert.equal(raw.toLowerCase().includes('privatekey'), false);
  assert.equal(raw.includes('"private'), false);
  assert.deepEqual(JSON.parse(raw), { trustAnchorsVersion: '0.1.0', anchors: [] });
  const result = validateAnchorsFile(PLATFORM_FILE, REPO_ROOT);
  assert.equal(result.trustAnchorsVersion, '0.1.0');
  assert.deepEqual(result.anchors, []);
  assert.equal(result.active, 0);
  assert.equal(result.revoked, 0);
  assert.equal(result.file, resolve(PLATFORM_FILE));
  assert.equal(ANCHORS_RELATIVE_PATH, 'release/trust-anchors.json');
  assert.equal(ANCHORS_VERSION, '0.1.0');
  assert.equal(
    main(['validate'], { repositoryRoot: REPO_ROOT }),
    `RELEASE_TRUST_ANCHORS_VALID version=0.1.0 anchors=0 active=0 revoked=0 file=${resolve(PLATFORM_FILE)}`,
  );
});

test('P2 — valid fixtures hold one anchor per trust level and match the P3 public vectors', () => {
  const twoLevels = validateAnchorsFile(join(FIXTURES, 'valid-two-levels.json'), REPO_ROOT);
  assert.equal(twoLevels.anchors.length, 2);
  assert.equal(twoLevels.active, 2);
  assert.equal(twoLevels.revoked, 0);
  assert.deepEqual(twoLevels.anchors.map((entry) => entry.trustLevel), TRUST_LEVELS);
  for (const [index, name] of ['platform-first-party', 'approved-module-package'].entries()) {
    const vector = JSON.parse(readFileSync(join(VECTORS, `${name}.json`), 'utf8'));
    const fixture = twoLevels.anchors[index];
    assert.equal(fixture.keyId, vector.anchor.keyId);
    assert.equal(fixture.publicKey, vector.anchor.publicKey);
    assert.equal(fixture.trustLevel, vector.anchor.trustLevel);
    assert.equal(fixture.keyId, createHash('sha256').update(Buffer.from(fixture.publicKey, 'base64')).digest('hex'));
  }
  const revoked = validateAnchorsFile(join(FIXTURES, 'revoked.json'), REPO_ROOT);
  assert.equal(revoked.anchors.length, 1);
  assert.equal(revoked.active, 0);
  assert.equal(revoked.revoked, 1);
  assert.equal(revoked.anchors[0].status, 'revoked');
  const outOfWindow = validateAnchorsFile(join(FIXTURES, 'out-of-window.json'), REPO_ROOT);
  assert.equal(outOfWindow.anchors.length, 1);
  assert.equal(outOfWindow.anchors[0].notBefore, '2026-12-21T08:00:01Z');
});

test('P2 — the anchor document shape is closed, versioned and bounded', () => {
  for (const bad of [null, [], 'text', 42]) refuses(() => validateTrustAnchors(bad), 'INVALID_RECORD');
  refuses(() => validateTrustAnchors({ ...documentWith(), extra: 1 }), 'UNKNOWN_FIELD');
  refuses(() => validateTrustAnchors({ anchors: [] }), 'MISSING_FIELD');
  refuses(() => validateTrustAnchors({ trustAnchorsVersion: '0.1.0' }), 'MISSING_FIELD');
  refuses(() => validateTrustAnchors({ trustAnchorsVersion: '0.2.0', anchors: [] }), 'ANCHORS_VERSION_UNSUPPORTED');
  refuses(() => validateTrustAnchors({ trustAnchorsVersion: 1, anchors: [] }), 'INVALID_RECORD');
  refuses(() => validateTrustAnchors({ trustAnchorsVersion: '0.1.0', anchors: 'none' }), 'INVALID_RECORD');
  refuses(() => validateTrustAnchors(documentWith(...Array.from({ length: 257 }, () => anchor()))),
    'SIZE_LIMIT_EXCEEDED');
  assert.deepEqual(Object.keys(anchor()), ANCHOR_FIELDS);
  assert.deepEqual(Object.keys(documentWith()), ANCHORS_ROOT_FIELDS);
});

test('P2 — every anchor fact is validated fail-closed against an Ed25519 SPKI key', () => {
  refuses(() => validateTrustAnchors(documentWith({ ...anchor(), extra: 'x' })), 'UNKNOWN_FIELD');
  refuses(() => validateTrustAnchors(documentWith({ ...anchor(), notAfter: undefined })), 'MISSING_FIELD');
  refuses(() => validateTrustAnchors(documentWith([anchor()])), 'INVALID_RECORD');
  const missingKeyId = anchor();
  delete missingKeyId.keyId;
  refuses(() => validateTrustAnchors(documentWith(missingKeyId)), 'MISSING_FIELD');
  for (const keyId of ['ABC', FIRST_PARTY_KEY_ID.toUpperCase(), 42, null]) {
    refuses(() => validateTrustAnchors(documentWith(anchor({ keyId }))), 'TRUST_ANCHOR_INVALID');
  }
  for (const algorithm of ['RSA', 'ed25519', 'Ed448', null, 1]) {
    refuses(() => validateTrustAnchors(documentWith(anchor({ algorithm }))), 'TRUST_ANCHOR_INVALID');
  }
  for (const trustLevel of ['third-party', 'platform-first', '', null]) {
    refuses(() => validateTrustAnchors(documentWith(anchor({ trustLevel }))), 'TRUST_ANCHOR_INVALID');
  }
  for (const status of ['suspended', 'Active', '', null]) {
    refuses(() => validateTrustAnchors(documentWith(anchor({ status }))), 'TRUST_ANCHOR_INVALID');
  }
  for (const notBefore of [
    '2026-01-01', '2026-01-01T00:00:00.000Z', '2026-01-01T00:00:00+00:00', '2026-01-01 00:00:00Z',
    '2026-02-30T00:00:00Z', '2026-01-01T24:00:00Z', '2026-12-31T23:59:60Z', '2026-01-01t00:00:00z', null,
  ]) {
    refuses(() => validateTrustAnchors(documentWith(anchor({ notBefore }))), 'TRUST_ANCHOR_INVALID');
  }
  refuses(() => validateTrustAnchors(documentWith(anchor({ notAfter: '2025-12-31T23:59:59Z' }))),
    'TRUST_ANCHOR_INVALID');
  refuses(() => validateTrustAnchors(documentWith(anchor({ notAfter: '2026-12-31' }))), 'TRUST_ANCHOR_INVALID');
  assert.equal(
    validateTrustAnchors(documentWith(anchor({ notAfter: '2026-01-01T00:00:00Z' }))).anchors[0].notAfter,
    '2026-01-01T00:00:00Z',
  );
  refuses(() => validateTrustAnchors(documentWith(anchor({ publicKey: null }))), 'TRUST_ANCHOR_INVALID');
  refuses(() => validateTrustAnchors(documentWith(anchor({ publicKey: 'not base64!' }))), 'TRUST_ANCHOR_INVALID');
  refuses(() => validateTrustAnchors(documentWith(anchor({ publicKey: FIRST_PARTY_PUBLIC_KEY.slice(0, -1) }))),
    'TRUST_ANCHOR_INVALID');
  refuses(() => validateTrustAnchors(documentWith(anchor({ publicKey: APPROVED_PUBLIC_KEY }))),
    'TRUST_ANCHOR_INVALID');
  refuses(() => validateTrustAnchors(documentWith(p256Anchor())), 'TRUST_ANCHOR_INVALID');
  const garbage = Buffer.from('not a public key').toString('base64');
  refuses(() => validateTrustAnchors(documentWith(anchor({
    keyId: createHash('sha256').update(Buffer.from('not a public key')).digest('hex'),
    publicKey: garbage,
  }))), 'TRUST_ANCHOR_INVALID');
  const preserved = validateTrustAnchors(documentWith(anchor({ trustLevel: 'approved-module-package' })));
  assert.equal(preserved.anchors[0].trustLevel, 'approved-module-package');
  assert.equal(preserved.trustAnchorsVersion, ANCHORS_VERSION);
});

test('P2 — prohibited content and oversized anchor values are refused', () => {
  for (const trustLevel of ['javascript:alert', 'JAVASCRIPT:alert', 'data:text/html', 'class:foo', 'jar:file']) {
    refuses(() => validateTrustAnchors(documentWith(anchor({ trustLevel }))), 'UNSUPPORTED_PACKAGE_CONTENT');
  }
  refuses(() => validateTrustAnchors(documentWith(anchor({ status: 'eval(x)' }))), 'UNSUPPORTED_PACKAGE_CONTENT');
  refuses(() => validateTrustAnchors(documentWith(anchor({ algorithm: 'bearer token' }))),
    'UNSUPPORTED_PACKAGE_CONTENT');
  refuses(() => validateTrustAnchors(documentWith(anchor({ notBefore: 'password=x' }))),
    'UNSUPPORTED_PACKAGE_CONTENT');
  refuses(() => validateTrustAnchors(documentWith(anchor({ notAfter: '<script>x' }))),
    'UNSUPPORTED_PACKAGE_CONTENT');
  refuses(() => validateTrustAnchors(documentWith(anchor({ publicKey: 'A'.repeat(129) }))), 'SIZE_LIMIT_EXCEEDED');
  refuses(() => validateTrustAnchors(documentWith(anchor({ notBefore: '1'.repeat(257) }))), 'SIZE_LIMIT_EXCEEDED');
  refuses(() => validateTrustAnchors(documentWith(anchor({ notAfter: 'x'.repeat(257) }))), 'SIZE_LIMIT_EXCEEDED');
  assert.deepEqual(SHARED_CODES, [
    'TRUST_ANCHOR_INVALID', 'SIZE_LIMIT_EXCEEDED', 'UNSUPPORTED_PACKAGE_CONTENT', 'INVALID_RECORD',
    'UNKNOWN_FIELD', 'MISSING_FIELD',
  ]);
  assert.deepEqual(TRUST_LEVELS, ['platform-first-party', 'approved-module-package']);
  assert.deepEqual(ANCHOR_STATUSES, ['active', 'revoked']);
});

test('P2 — keys appear once in the file and rotation windows stay continuous per level', () => {
  refuses(() => validateTrustAnchors(documentWith(anchor(), anchor())), 'TRUST_ANCHOR_INVALID');
  refuses(() => validateTrustAnchors(documentWith(anchor(), anchor({ status: 'revoked' }))),
    'TRUST_ANCHOR_INVALID');
  const first = anchor({ notBefore: '2026-01-01T00:00:00Z', notAfter: '2026-06-01T00:00:00Z' });
  const touching = ephemeralAnchor({ notBefore: '2026-06-01T00:00:00Z', notAfter: '2026-12-01T00:00:00Z' });
  const overlapping = ephemeralAnchor({ notBefore: '2026-05-01T00:00:00Z', notAfter: '2026-12-01T00:00:00Z' });
  const gapped = ephemeralAnchor({ notBefore: '2026-06-01T00:00:01Z', notAfter: '2026-12-01T00:00:00Z' });
  assert.equal(validateTrustAnchors(documentWith(first, touching)).anchors.length, 2);
  assert.equal(validateTrustAnchors(documentWith(first, overlapping)).anchors.length, 2);
  refuses(() => validateTrustAnchors(documentWith(first, gapped)), 'ROTATION_GAP');
  const openEnded = anchor();
  const later = ephemeralAnchor({ notBefore: '2027-01-01T00:00:00Z', notAfter: '2028-01-01T00:00:00Z' });
  assert.equal(validateTrustAnchors(documentWith(openEnded, later)).anchors.length, 2);
  const otherLevel = ephemeralAnchor({
    trustLevel: 'approved-module-package', notBefore: '2027-01-01T00:00:00Z', notAfter: '2028-01-01T00:00:00Z',
  });
  assert.equal(validateTrustAnchors(documentWith(first, otherLevel)).anchors.length, 2);
});

test('P2 — shared invalid fixtures are refused with the verifier anchor vocabulary', () => {
  for (const name of ['invalid-public-key-mismatch', 'invalid-algorithm', 'invalid-base64', 'invalid-window']) {
    refuses(() => validateAnchorsFile(join(FIXTURES, `${name}.json`), REPO_ROOT), 'TRUST_ANCHOR_INVALID');
  }
});

test('P2 — the anchor file must be an absolute regular file inside the repository', (t) => {
  const scratch = join(REPO_ROOT, 'tmp');
  mkdirSync(scratch, { recursive: true });
  const prefix = `authority-p2-${process.pid}-${Date.now()}`;
  const cleanup = [];
  t.after(() => {
    for (const file of cleanup) rmSync(file, { force: true });
  });
  const blank = join(scratch, `${prefix}-blank.json`);
  writeFileSync(blank, '');
  cleanup.push(blank);
  const huge = join(scratch, `${prefix}-huge.json`);
  writeFileSync(huge, JSON.stringify(documentWith(anchor())).padEnd(65 * 1024, ' '));
  cleanup.push(huge);
  const malformed = join(scratch, `${prefix}-malformed.json`);
  writeFileSync(malformed, '{"trustAnchorsVersion": "0.1.0", "anchors": [}\n');
  cleanup.push(malformed);
  const outside = join(resolve(REPO_ROOT, '..'), `${prefix}-outside.json`);
  writeFileSync(outside, JSON.stringify(documentWith()));
  cleanup.push(outside);

  refuses(() => validateAnchorsFilePath('release/trust-anchors.json', REPO_ROOT), 'ANCHORS_FILE_NOT_ABSOLUTE');
  refuses(() => validateAnchorsFilePath(null, REPO_ROOT), 'ANCHORS_FILE_REQUIRED');
  refuses(() => validateAnchorsFilePath('', REPO_ROOT), 'ANCHORS_FILE_REQUIRED');
  refuses(() => validateAnchorsFilePath(`${PLATFORM_FILE}\n`, REPO_ROOT), 'ANCHORS_FILE_NOT_ABSOLUTE');
  refuses(() => validateAnchorsFilePath(outside, REPO_ROOT), 'ANCHORS_FILE_OUTSIDE_REPOSITORY');
  refuses(() => validateAnchorsFilePath(REPO_ROOT, REPO_ROOT), 'ANCHORS_FILE_OUTSIDE_REPOSITORY');
  refuses(() => validateAnchorsFilePath(join(scratch, `${prefix}-absent.json`), REPO_ROOT), 'ANCHORS_FILE_MISSING');
  refuses(() => validateAnchorsFilePath(FIXTURES, REPO_ROOT), 'ANCHORS_FILE_NOT_A_FILE');
  refuses(() => validateAnchorsFilePath(blank, REPO_ROOT), 'ANCHORS_FILE_BOUNDS');
  refuses(() => validateAnchorsFilePath(huge, REPO_ROOT), 'ANCHORS_FILE_BOUNDS');
  refuses(() => validateAnchorsFile(malformed, REPO_ROOT), 'ANCHORS_INVALID_JSON');
  assert.equal(validateAnchorsFilePath(PLATFORM_FILE, REPO_ROOT), resolve(PLATFORM_FILE));
});

test('P2 — arguments and CLI validate read-only and fail closed with bounded output', () => {
  assert.deepEqual(parseArguments(['validate']), { command: 'validate' });
  assert.deepEqual(parseArguments(['validate', '--file', 'C:/anchors.json']),
    { command: 'validate', file: 'C:/anchors.json' });
  for (const args of [[], ['verify'], ['validate', '--file'], ['validate', '--file', 'a', '--file', 'b'],
    ['validate', '--other', 'x'], ['validate', 'extra']]) {
    refuses(() => parseArguments(args), 'ARGUMENTS_INVALID');
  }
  refuses(() => main(['verify']), 'ARGUMENTS_INVALID');
  const cli = spawnSync(process.execPath, [TOOL, 'validate'], { encoding: 'utf8' });
  assert.equal(cli.status, 0, cli.stderr);
  assert.equal(cli.stderr, '');
  assert.match(cli.stdout,
    /^RELEASE_TRUST_ANCHORS_VALID version=0\.1\.0 anchors=\d+ active=\d+ revoked=\d+ file=.+\n$/);
  assert.equal(cli.stdout.includes(FIRST_PARTY_PUBLIC_KEY), false);
  const fixture = join(FIXTURES, 'valid-two-levels.json');
  const valid = spawnSync(process.execPath, [TOOL, 'validate', '--file', fixture], { encoding: 'utf8' });
  assert.equal(valid.status, 0, valid.stderr);
  assert.equal(valid.stdout,
    `RELEASE_TRUST_ANCHORS_VALID version=0.1.0 anchors=2 active=2 revoked=0 file=${resolve(fixture)}\n`);
  const invalid = spawnSync(process.execPath, [
    TOOL, 'validate', '--file', join(FIXTURES, 'invalid-algorithm.json'),
  ], { encoding: 'utf8' });
  assert.equal(invalid.status, 2);
  assert.equal(invalid.stdout, '');
  assert.equal(invalid.stderr.trim(), 'RELEASE_TRUST_ANCHORS_REFUSED TRUST_ANCHOR_INVALID');
  const relative = spawnSync(process.execPath, [TOOL, 'validate', '--file', 'release/trust-anchors.json'], {
    encoding: 'utf8',
  });
  assert.equal(relative.status, 2);
  assert.equal(relative.stdout, '');
  assert.equal(relative.stderr.trim(), 'RELEASE_TRUST_ANCHORS_REFUSED ANCHORS_FILE_NOT_ABSOLUTE');
});

test('P2 — the tool source is import-free, read-only and independent from production sources', () => {
  const source = readFileSync(TOOL, 'utf8');
  assert.equal(/^\s*import\s/m.test(source), false);
  assert.equal(source.includes('import('), false);
  assert.equal(/\brequire\s*\(/.test(source), false);
  assert.equal(source.includes('new Function'), false);
  assert.equal(source.includes("process.getBuiltinModule('node:crypto')"), true);
  assert.equal(source.includes("process.getBuiltinModule('node:fs')"), true);
  assert.equal(source.includes("process.getBuiltinModule('node:path')"), true);
  assert.equal(source.includes("process.getBuiltinModule('node:url')"), true);
  for (const token of [
    'writeFileSync', 'appendFileSync', 'unlinkSync', 'rmSync', 'renameSync', 'mkdirSync', 'copyFileSync',
    "getBuiltinModule('node:http')", "getBuiltinModule('node:https')", "getBuiltinModule('node:net')", 'fetch(',
  ]) {
    assert.equal(source.includes(token), false, `unexpected token ${token}`);
  }
  assert.equal(source.includes("refuse('TRUST_ANCHOR_INVALID')"), true);
});

test('P2 — committed anchor fixtures hold public material only', () => {
  const files = [PLATFORM_FILE, ...readdirSync(FIXTURES).sort().map((name) => join(FIXTURES, name))];
  assert.equal(files.length, 8);
  for (const file of files) {
    const raw = readFileSync(file, 'utf8');
    assert.equal(raw.includes('PRIVATE KEY'), false, file);
    assert.equal(raw.toLowerCase().includes('privatekey'), false, file);
    assert.equal(raw.includes('"private'), false, file);
    const parsed = JSON.parse(raw);
    assert.equal(parsed.trustAnchorsVersion, '0.1.0', file);
    assert.equal(Array.isArray(parsed.anchors), true, file);
  }
});
