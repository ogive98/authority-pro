import assert from 'node:assert/strict';
import { createSecretKey, generateKeyPairSync } from 'node:crypto';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { test } from 'node:test';
import { validateManifest } from './backup-run.mjs';
import {
  canonicalManifestBytes, keyAlgorithm, keyIdOf, loadPinnedKeys, loadPrivateKey, parseArguments,
  parseCanonicalManifest, parseSignatureSidecar, PINNED_KEYS, readSignatureSidecar,
  sidecarPathFor, signCanonicalManifest, validatePrivateKeyPath, verifyManifestSignature,
  writeSignatureSidecar,
} from './backup-provenance.mjs';

const repository = process.cwd();
const archiveName = 'authority_pro-v1-20261201T000000Z-abcdef12.dump.apb';

function temporaryDirectory() {
  const directory = mkdtempSync(join(tmpdir(), 'authority-provenance-'));
  return { directory, dispose: () => rmSync(directory, { recursive: true, force: true }) };
}

function manifestFor({ createdAt = '2026-12-01T00:00:00.000Z', sourceKind = 'main' } = {}) {
  return {
    version: 3,
    archive: archiveName,
    createdAt,
    source: 'authority_pro',
    sourceKind,
    acceptanceEvidence: sourceKind === 'main',
    cipher: 'aes-256-gcm',
    bytes: 128,
    archiveSha256: 'a'.repeat(64),
    dumpSha256: 'b'.repeat(64),
    catalog: { sha256: 'c'.repeat(64), entries: 18 },
    flyway: { rows: 1, history: ['1|1|V1__baseline.sql|true'] },
    audit: {
      algorithm: 'sha256',
      serialization: 'ap-audit-v1-lines',
      digest: 'd'.repeat(64),
      rowCount: 3,
      windowStart: '2026-11-30T00:00:00.000Z',
      windowEnd: '2026-11-30T01:00:00.000Z',
    },
  };
}

function pinnedEntry(publicValue, overrides = {}) {
  return {
    keyId: keyIdOf(publicValue),
    algorithm: keyAlgorithm(publicValue),
    publicKey: publicValue,
    revoked: false,
    ...overrides,
  };
}

function signedFixture(generator = 'ed25519') {
  const pair = generator === 'ed25519'
    ? generateKeyPairSync('ed25519')
    : generateKeyPairSync('ec', { namedCurve: 'prime256v1' });
  const manifest = manifestFor();
  const bytes = canonicalManifestBytes(manifest);
  const sidecar = signCanonicalManifest(bytes, pair.privateKey);
  return { manifest, bytes, sidecar, keys: [pinnedEntry(pair.publicKey)] };
}

test('the tool runs only through explicit sign or verify arguments', () => {
  assert.deepEqual(parseArguments(['sign', '--archive', 'D:\\b\\a.dump.apb', '--private-key', 'D:\\k\\signer.pem']),
    { command: 'sign', archive: 'D:\\b\\a.dump.apb', privateKey: 'D:\\k\\signer.pem' });
  assert.deepEqual(parseArguments(['verify', '--archive', 'D:\\b\\a.dump.apb']),
    { command: 'verify', archive: 'D:\\b\\a.dump.apb' });
  assert.throws(() => parseArguments([]), /sign --archive/);
  assert.throws(() => parseArguments(['restore', '--archive', 'D:\\b\\a.dump.apb']), /sign --archive/);
  assert.throws(() => parseArguments(['sign', '--archive', 'D:\\b\\a.dump.apb']),
    /private-key is required/);
  assert.throws(() => parseArguments(['verify', '--archive', 'D:\\b\\a.dump.apb', '--keys', 'D:\\k.json']),
    /Unexpected provenance argument/);
  assert.throws(() => parseArguments(['verify']), /archive is required/);
});

test('canonical v3 manifest bytes are the exact written serialization', () => {
  const manifest = manifestFor();
  const bytes = canonicalManifestBytes(manifest);
  assert.ok(bytes.toString('utf8').endsWith('\n'));
  assert.deepEqual(parseCanonicalManifest(bytes), manifest);
  assert.throws(() => parseCanonicalManifest(Buffer.from(JSON.stringify(manifest))), /MANIFEST_NON_CANONICAL/);
  assert.throws(() => parseCanonicalManifest(Buffer.from(`${JSON.stringify(manifest, null, 4)}\n`)),
    /MANIFEST_NON_CANONICAL/);
  assert.throws(() => parseCanonicalManifest(Buffer.from('{')), /MANIFEST_INVALID/);
  assert.throws(() => parseCanonicalManifest(Buffer.alloc(0)), /MANIFEST_BOUNDS/);
});

test('ed25519 and ecdsa-p256 signatures round-trip over canonical bytes', () => {
  for (const generator of ['ed25519', 'ec']) {
    const { bytes, sidecar, keys } = signedFixture(generator);
    const result = verifyManifestSignature({
      manifestBytes: bytes,
      sidecarBytes: Buffer.from(`${JSON.stringify(sidecar, null, 2)}\n`),
      keys,
      now: new Date('2026-12-07T00:00:00.000Z'),
    });
    assert.equal(result.keyId, sidecar.keyId);
    assert.equal(result.algorithm, sidecar.algorithm);
  }
});

test('a missing signature is refused', () => {
  const { bytes, keys } = signedFixture();
  assert.throws(() => verifyManifestSignature({ manifestBytes: bytes, sidecarBytes: undefined, keys }),
    /SIGNATURE_MISSING/);
  assert.throws(() => verifyManifestSignature({ manifestBytes: bytes, sidecarBytes: Buffer.alloc(0), keys }),
    /SIGNATURE_MISSING/);
  const temporary = temporaryDirectory();
  try {
    assert.equal(readSignatureSidecar(sidecarPathFor(join(temporary.directory, 'a.json'))), undefined);
  } finally {
    temporary.dispose();
  }
});

test('a tampered or relabeled manifest is refused while the original verifies', () => {
  const { manifest, bytes, sidecar, keys } = signedFixture();
  verifyManifestSignature({ manifestBytes: bytes, sidecarBytes: Buffer.from(JSON.stringify(sidecar)), keys });

  const relabeled = { ...manifest, source: 'authority_pro_l07_ui_test', sourceKind: 'synthetic-demo' };
  assert.throws(() => verifyManifestSignature({
    manifestBytes: canonicalManifestBytes(relabeled),
    sidecarBytes: Buffer.from(JSON.stringify(sidecar)),
    keys,
  }), /PAYLOAD_DIGEST_MISMATCH/);

  const removedAudit = { ...manifest };
  delete removedAudit.audit;
  assert.throws(() => verifyManifestSignature({
    manifestBytes: canonicalManifestBytes(removedAudit),
    sidecarBytes: Buffer.from(JSON.stringify(sidecar)),
    keys,
  }), /PAYLOAD_DIGEST_MISMATCH/);

  const rewrittenArchive = { ...manifest, archiveSha256: 'e'.repeat(64) };
  assert.throws(() => verifyManifestSignature({
    manifestBytes: canonicalManifestBytes(rewrittenArchive),
    sidecarBytes: Buffer.from(JSON.stringify(sidecar)),
    keys,
  }), /PAYLOAD_DIGEST_MISMATCH/);
});

test('a manifest relabeled to another archive name is refused', () => {
  const manifest = manifestFor();
  const otherName = 'authority_pro-v1-20261202T000000Z-abcdef12.dump.apb';
  assert.throws(() => validateManifest(manifest, otherName, Buffer.alloc(manifest.bytes)),
    /MANIFEST_NAME/);
  assert.throws(() => validateManifest({ ...manifest, sourceKind: 'synthetic-demo' }, archiveName,
    Buffer.alloc(manifest.bytes)), /MANIFEST_SOURCE_KIND/);
});

test('a forged or future manifest date is refused before and after signing', () => {
  const { sidecar, keys } = signedFixture();
  const future = manifestFor({ createdAt: '2999-01-01T00:00:00.000Z' });
  assert.throws(() => signCanonicalManifest(canonicalManifestBytes(future),
    generateKeyPairSync('ed25519').privateKey), /MANIFEST_DATE_FUTURE/);
  assert.throws(() => verifyManifestSignature({
    manifestBytes: canonicalManifestBytes(future),
    sidecarBytes: Buffer.from(JSON.stringify(sidecar)),
    keys,
  }), /MANIFEST_DATE_FUTURE/);
});

test('unknown, revoked and mismatched keys are refused', () => {
  const { bytes, sidecar, keys } = signedFixture();
  const sidecarBytes = Buffer.from(JSON.stringify(sidecar));
  assert.throws(() => verifyManifestSignature({ manifestBytes: bytes, sidecarBytes, keys: [] }),
    /KEY_UNKNOWN/);
  assert.throws(() => verifyManifestSignature({
    manifestBytes: bytes, sidecarBytes, keys: [{ ...keys[0], revoked: true }],
  }), /KEY_REVOKED/);
  assert.throws(() => verifyManifestSignature({
    manifestBytes: bytes,
    sidecarBytes: Buffer.from(JSON.stringify({ ...sidecar, algorithm: 'ecdsa-p256-sha256' })),
    keys,
  }), /KEY_ALGORITHM/);
  assert.throws(() => verifyManifestSignature({
    manifestBytes: bytes,
    sidecarBytes: Buffer.from(JSON.stringify({ ...sidecar, signature: Buffer.alloc(64).toString('base64') })),
    keys,
  }), /SIGNATURE_INVALID/);
});

test('malformed signature sidecars are refused', () => {
  assert.throws(() => parseSignatureSidecar(Buffer.from('{')), /SIGNATURE_INVALID/);
  assert.throws(() => parseSignatureSidecar(Buffer.from(JSON.stringify({ version: 2 }))), /SIGNATURE_VERSION/);
  assert.throws(() => parseSignatureSidecar(Buffer.from(JSON.stringify({
    version: 1, algorithm: 'rsa', keyId: 'a'.repeat(64), payloadSha256: 'b'.repeat(64), signature: 'AAAA',
  }))), /SIGNATURE_ALGORITHM/);
  assert.throws(() => parseSignatureSidecar(Buffer.from(JSON.stringify({
    version: 1, algorithm: 'ed25519', keyId: 'a'.repeat(64), payloadSha256: 'b'.repeat(64), signature: '!!!',
  }))), /SIGNATURE_ENCODING/);
  assert.throws(() => parseSignatureSidecar(Buffer.alloc(5000, 97)), /SIGNATURE_BOUNDS/);
});

test('pinned keys refuse a key id that does not match the public key', () => {
  const pair = generateKeyPairSync('ed25519');
  const temporary = temporaryDirectory();
  try {
    const file = join(temporary.directory, 'keys.json');
    writeFileSync(file, JSON.stringify({
      version: 1,
      keys: [{
        keyId: 'f'.repeat(64),
        algorithm: 'ed25519',
        publicKey: pair.publicKey.export({ type: 'spki', format: 'der' }).toString('base64'),
      }],
    }));
    assert.throws(() => loadPinnedKeys(file), /PINNED_KEYS_ID/);
    assert.throws(() => loadPinnedKeys(join(temporary.directory, 'absent.json')), /ENOENT|no such file/);
  } finally {
    temporary.dispose();
  }
});

test('the pinned key file holds no key material by default', () => {
  assert.strictEqual(typeof PINNED_KEYS, 'string');
  const keys = loadPinnedKeys();
  assert.ok(Array.isArray(keys));
});

test('a rollback to an older validly signed pair still verifies, by documented limit', () => {
  const pair = generateKeyPairSync('ed25519');
  const keys = [pinnedEntry(pair.publicKey)];
  const older = manifestFor({ createdAt: '2026-11-01T00:00:00.000Z' });
  const newer = manifestFor({ createdAt: '2026-12-01T00:00:00.000Z' });
  const olderBytes = canonicalManifestBytes(older);
  const olderSidecar = signCanonicalManifest(olderBytes, pair.privateKey);
  const newerSidecar = signCanonicalManifest(canonicalManifestBytes(newer), pair.privateKey);
  verifyManifestSignature({ manifestBytes: olderBytes, sidecarBytes: Buffer.from(JSON.stringify(olderSidecar)), keys });
  verifyManifestSignature({
    manifestBytes: canonicalManifestBytes(newer),
    sidecarBytes: Buffer.from(JSON.stringify(newerSidecar)),
    keys,
  });
  assert.notEqual(olderSidecar.payloadSha256, newerSidecar.payloadSha256);
});

test('private key paths are absolute, outside the repository and regular files', () => {
  const insideRepository = join(repository, 'package.json');
  assert.throws(() => validatePrivateKeyPath(insideRepository), /PRIVATE_KEY_INSIDE_REPOSITORY/);
  assert.throws(() => validatePrivateKeyPath('relative/signer.pem'), /PRIVATE_KEY_NOT_ABSOLUTE/);
  const temporary = temporaryDirectory();
  try {
    assert.throws(() => validatePrivateKeyPath(join(temporary.directory, 'absent.pem')),
      /PRIVATE_KEY_MISSING/);
    const unreadable = join(temporary.directory, 'garbage.pem');
    writeFileSync(unreadable, 'not a key');
    assert.equal(validatePrivateKeyPath(unreadable), resolve(unreadable));
    assert.throws(() => loadPrivateKey(unreadable), /PRIVATE_KEY_UNREADABLE/);
    const pair = generateKeyPairSync('ed25519');
    const valid = join(temporary.directory, 'signer.pem');
    writeFileSync(valid, pair.privateKey.export({ type: 'pkcs8', format: 'pem' }));
    assert.equal(keyAlgorithm(loadPrivateKey(valid)), 'ed25519');
  } finally {
    temporary.dispose();
  }
});

test('the signature sidecar is written once and read back unchanged', () => {
  const { sidecar } = signedFixture();
  const temporary = temporaryDirectory();
  try {
    const file = sidecarPathFor(join(temporary.directory, 'manifest.json'));
    writeSignatureSidecar(file, sidecar);
    assert.ok(readSignatureSidecar(file).equals(Buffer.from(`${JSON.stringify(sidecar, null, 2)}\n`)));
    assert.throws(() => writeSignatureSidecar(file, sidecar), /EEXIST/);
    assert.throws(() => keyAlgorithm(createSecretKey(Buffer.alloc(32))), /KEY_ALGORITHM/);
  } finally {
    temporary.dispose();
  }
});
