import assert from 'node:assert/strict';
import {
  createHash, createPrivateKey, createPublicKey, sign as cryptoSign, verify as cryptoVerify, KeyObject,
} from 'node:crypto';
import { existsSync, lstatSync, readFileSync, writeFileSync } from 'node:fs';
import { basename, dirname, isAbsolute, join, resolve, sep } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const maxManifest = 1024 * 1024;
const maxSidecar = 4096;
const maxPrivateKey = 16 * 1024;
const maxPinnedKeys = 64 * 1024;
const algorithms = ['ed25519', 'ecdsa-p256-sha256'];

export const PINNED_KEYS = join(root, 'tools', 'backup-provenance-keys.json');

const sha256 = value => createHash('sha256').update(value).digest('hex');

function outsideRepository(resolved, repositoryRoot) {
  const repository = resolve(repositoryRoot);
  return resolved !== repository && !resolved.startsWith(repository + sep);
}

export function canonicalManifestBytes(manifest) {
  assert.ok(manifest && typeof manifest === 'object' && !Array.isArray(manifest), 'MANIFEST_INVALID');
  return Buffer.from(`${JSON.stringify(manifest, null, 2)}\n`, 'utf8');
}

export function parseCanonicalManifest(bytes) {
  assert.ok(Buffer.isBuffer(bytes) && bytes.length > 0 && bytes.length <= maxManifest, 'MANIFEST_BOUNDS');
  const text = bytes.toString('utf8');
  assert.ok(Buffer.from(text, 'utf8').equals(bytes), 'MANIFEST_ENCODING');
  let manifest;
  try {
    manifest = JSON.parse(text);
  } catch {
    throw new Error('MANIFEST_INVALID');
  }
  assert.ok(canonicalManifestBytes(manifest).equals(bytes), 'MANIFEST_NON_CANONICAL');
  return manifest;
}

export function keyAlgorithm(key) {
  assert.ok(key instanceof KeyObject, 'KEY_INVALID');
  if (key.asymmetricKeyType === 'ed25519') return 'ed25519';
  if (key.asymmetricKeyType === 'ec' && key.asymmetricKeyDetails?.namedCurve === 'prime256v1') {
    return 'ecdsa-p256-sha256';
  }
  throw new Error('KEY_ALGORITHM');
}

export function keyIdOf(publicKey) {
  keyAlgorithm(publicKey);
  return sha256(publicKey.export({ type: 'spki', format: 'der' }));
}

function refuseFutureDate(manifest, now) {
  assert.ok(now instanceof Date && Number.isFinite(now.getTime()), 'PROVENANCE_DATE');
  const created = Date.parse(manifest.createdAt);
  assert.ok(Number.isFinite(created) && new Date(created).toISOString() === manifest.createdAt,
    'MANIFEST_DATE');
  assert.ok(created <= now.getTime(), 'MANIFEST_DATE_FUTURE');
}

export function signCanonicalManifest(bytes, privateKey, { now = new Date() } = {}) {
  const manifest = parseCanonicalManifest(bytes);
  refuseFutureDate(manifest, now);
  const algorithm = keyAlgorithm(privateKey);
  const publicKey = createPublicKey(privateKey);
  assert.equal(keyAlgorithm(publicKey), algorithm, 'KEY_ALGORITHM');
  const signature = algorithm === 'ed25519'
    ? cryptoSign(null, bytes, privateKey)
    : cryptoSign('sha256', bytes, { key: privateKey, dsaEncoding: 'der' });
  return {
    version: 1,
    algorithm,
    keyId: keyIdOf(publicKey),
    payloadSha256: sha256(bytes),
    signature: signature.toString('base64'),
  };
}

export function parseSignatureSidecar(bytes) {
  assert.ok(Buffer.isBuffer(bytes) && bytes.length > 0, 'SIGNATURE_MISSING');
  assert.ok(bytes.length <= maxSidecar, 'SIGNATURE_BOUNDS');
  let record;
  try {
    record = JSON.parse(bytes.toString('utf8'));
  } catch {
    throw new Error('SIGNATURE_INVALID');
  }
  assert.ok(record && typeof record === 'object' && !Array.isArray(record), 'SIGNATURE_INVALID');
  assert.equal(record.version, 1, 'SIGNATURE_VERSION');
  assert.ok(algorithms.includes(record.algorithm), 'SIGNATURE_ALGORITHM');
  assert.match(String(record.keyId), /^[0-9a-f]{64}$/, 'SIGNATURE_KEY_ID');
  assert.match(String(record.payloadSha256), /^[0-9a-f]{64}$/, 'SIGNATURE_PAYLOAD');
  assert.equal(typeof record.signature, 'string', 'SIGNATURE_INVALID');
  const signature = Buffer.from(record.signature, 'base64');
  assert.equal(signature.toString('base64'), record.signature, 'SIGNATURE_ENCODING');
  assert.ok(signature.length >= 8 && signature.length <= 256, 'SIGNATURE_BOUNDS');
  return { ...record, bytes: signature };
}

export function loadPinnedKeys(file = PINNED_KEYS) {
  const stat = lstatSync(file);
  assert.ok(stat.isFile() && !stat.isSymbolicLink(), 'PINNED_KEYS_NOT_A_FILE');
  assert.ok(stat.size > 0 && stat.size <= maxPinnedKeys, 'PINNED_KEYS_BOUNDS');
  const parsed = JSON.parse(readFileSync(file, 'utf8'));
  assert.equal(parsed.version, 1, 'PINNED_KEYS_VERSION');
  assert.ok(Array.isArray(parsed.keys), 'PINNED_KEYS_INVALID');
  return parsed.keys.map(entry => {
    assert.ok(entry && typeof entry === 'object' && !Array.isArray(entry), 'PINNED_KEYS_INVALID');
    assert.match(String(entry.keyId), /^[0-9a-f]{64}$/, 'PINNED_KEYS_ID');
    assert.ok(algorithms.includes(entry.algorithm), 'PINNED_KEYS_ALGORITHM');
    assert.equal(typeof entry.publicKey, 'string', 'PINNED_KEYS_INVALID');
    const publicKey = createPublicKey({
      key: Buffer.from(entry.publicKey, 'base64'), format: 'der', type: 'spki',
    });
    assert.equal(keyIdOf(publicKey), entry.keyId, 'PINNED_KEYS_ID');
    assert.equal(keyAlgorithm(publicKey), entry.algorithm, 'PINNED_KEYS_ALGORITHM');
    return { keyId: entry.keyId, algorithm: entry.algorithm, publicKey, revoked: entry.revoked === true };
  });
}

export function verifyManifestSignature({ manifestBytes, sidecarBytes, keys, now = new Date() }) {
  const manifest = parseCanonicalManifest(manifestBytes);
  refuseFutureDate(manifest, now);
  const sidecar = parseSignatureSidecar(sidecarBytes);
  assert.equal(sidecar.payloadSha256, sha256(manifestBytes), 'PAYLOAD_DIGEST_MISMATCH');
  const entry = keys.find(candidate => candidate.keyId === sidecar.keyId);
  assert.ok(entry, 'KEY_UNKNOWN');
  assert.ok(entry.revoked !== true, 'KEY_REVOKED');
  assert.equal(entry.algorithm, sidecar.algorithm, 'KEY_ALGORITHM');
  const valid = sidecar.algorithm === 'ed25519'
    ? cryptoVerify(null, manifestBytes, entry.publicKey, sidecar.bytes)
    : cryptoVerify('sha256', manifestBytes, { key: entry.publicKey, dsaEncoding: 'der' }, sidecar.bytes);
  assert.ok(valid, 'SIGNATURE_INVALID');
  return { algorithm: sidecar.algorithm, keyId: sidecar.keyId };
}

export function validatePrivateKeyPath(value, repositoryRoot = root) {
  assert.equal(typeof value, 'string', 'PRIVATE_KEY_REQUIRED');
  assert.ok(value.length > 0 && value.length <= 1024 && isAbsolute(value), 'PRIVATE_KEY_NOT_ABSOLUTE');
  assert.ok(!/[\r\n\0]/.test(value), 'PRIVATE_KEY_INVALID');
  const resolved = resolve(value);
  assert.ok(outsideRepository(resolved, repositoryRoot), 'PRIVATE_KEY_INSIDE_REPOSITORY');
  assert.ok(existsSync(resolved), 'PRIVATE_KEY_MISSING');
  const stat = lstatSync(resolved);
  assert.ok(stat.isFile() && !stat.isSymbolicLink(), 'PRIVATE_KEY_NOT_A_FILE');
  assert.ok(stat.size > 0 && stat.size <= maxPrivateKey, 'PRIVATE_KEY_BOUNDS');
  return resolved;
}

export function loadPrivateKey(file, repositoryRoot = root) {
  const resolved = validatePrivateKeyPath(file, repositoryRoot);
  try {
    return createPrivateKey(readFileSync(resolved));
  } catch {
    throw new Error('PRIVATE_KEY_UNREADABLE');
  }
}

export function sidecarPathFor(manifestPath) {
  return `${manifestPath}.sig`;
}

export function writeSignatureSidecar(file, record) {
  writeFileSync(file, `${JSON.stringify(record, null, 2)}\n`, { flag: 'wx' });
  return file;
}

export function readSignatureSidecar(file) {
  if (!existsSync(file)) return undefined;
  const stat = lstatSync(file);
  assert.ok(stat.isFile() && !stat.isSymbolicLink(), 'SIGNATURE_NOT_A_FILE');
  assert.ok(stat.size > 0 && stat.size <= maxSidecar, 'SIGNATURE_BOUNDS');
  return readFileSync(file);
}

export function parseArguments(args) {
  assert.ok(Array.isArray(args) && (args[0] === 'sign' || args[0] === 'verify'),
    'The tool runs only as: sign --archive <absolute-file> --private-key <absolute-path> '
    + '| verify --archive <absolute-file>');
  const command = args[0];
  const allowed = command === 'sign' ? ['--archive', '--private-key'] : ['--archive'];
  const parsed = { command };
  for (let index = 1; index < args.length; index += 2) {
    const flag = args[index];
    assert.ok(allowed.includes(flag), `Unexpected provenance argument ${String(flag).slice(0, 40)}`);
    const key = flag.slice(2) === 'private-key' ? 'privateKey' : flag.slice(2);
    assert.ok(parsed[key] === undefined, `The ${key} is given once`);
    assert.ok(args[index + 1] !== undefined, `The ${key} is required`);
    parsed[key] = args[index + 1];
  }
  assert.ok(parsed.archive !== undefined, 'The archive is required');
  if (command === 'sign') assert.ok(parsed.privateKey !== undefined, 'The private-key is required');
  return parsed;
}

async function main(args) {
  const parsed = parseArguments(args);
  const { validateArchive, validateManifest } = await import('./backup-run.mjs');
  const archive = validateArchive(parsed.archive);
  const manifestBytes = readFileSync(archive.manifestPath);
  const manifest = parseCanonicalManifest(manifestBytes);
  validateManifest(manifest, archive.name, readFileSync(archive.path));
  assert.equal(basename(archive.manifestPath), `${manifest.archive}.json`, 'MANIFEST_NAME');
  if (parsed.command === 'sign') {
    const privateKey = loadPrivateKey(parsed.privateKey);
    const record = signCanonicalManifest(manifestBytes, privateKey);
    const sidecar = writeSignatureSidecar(sidecarPathFor(archive.manifestPath), record);
    return `BACKUP_PROVENANCE_SIGNED keyId=${record.keyId} algorithm=${record.algorithm} sidecar=${sidecar}`;
  }
  const result = verifyManifestSignature({
    manifestBytes,
    sidecarBytes: readSignatureSidecar(sidecarPathFor(archive.manifestPath)),
    keys: loadPinnedKeys(),
  });
  return `BACKUP_PROVENANCE_OK keyId=${result.keyId} algorithm=${result.algorithm}`;
}

const invokedDirectly = process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href;

if (invokedDirectly) {
  try {
    process.stdout.write(`${await main(process.argv.slice(2))}\n`);
  } catch (error) {
    process.stderr.write(`PROVENANCE_REFUSED ${String(error.message).slice(0, 200)}\n`);
    process.exitCode = 2;
  }
}
