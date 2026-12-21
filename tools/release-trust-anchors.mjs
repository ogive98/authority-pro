const { createHash, createPublicKey } = process.getBuiltinModule('node:crypto');
const { existsSync, lstatSync, readFileSync } = process.getBuiltinModule('node:fs');
const { dirname, isAbsolute, join, resolve, sep } = process.getBuiltinModule('node:path');
const { fileURLToPath, pathToFileURL } = process.getBuiltinModule('node:url');

const root = dirname(dirname(fileURLToPath(import.meta.url)));

export const ANCHORS_VERSION = '0.1.0';
export const ANCHORS_RELATIVE_PATH = 'release/trust-anchors.json';
export const ANCHORS_ROOT_FIELDS = Object.freeze(['trustAnchorsVersion', 'anchors']);
export const ANCHOR_FIELDS = Object.freeze([
  'keyId', 'algorithm', 'publicKey', 'trustLevel', 'status', 'notBefore', 'notAfter',
]);
export const TRUST_LEVELS = Object.freeze(['platform-first-party', 'approved-module-package']);
export const ANCHOR_STATUSES = Object.freeze(['active', 'revoked']);
export const SIGNATURE_ALGORITHM = 'Ed25519';
export const SHARED_CODES = Object.freeze([
  'TRUST_ANCHOR_INVALID', 'SIZE_LIMIT_EXCEEDED', 'UNSUPPORTED_PACKAGE_CONTENT', 'INVALID_RECORD',
  'UNKNOWN_FIELD', 'MISSING_FIELD',
]);

const MAX_ANCHORS = 256;
const MAX_TEXT = 256;
const MAX_ENCODED = 128;
const MAX_FILE = 64 * 1024;
const MAX_PATH = 1024;
const KEY_ID = /^[0-9a-f]{64}$/;
const INSTANT = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z$/;
const BOUNDED_CODE = /^[A-Z][A-Z0-9_]{2,}$/;
const PROHIBITED = Object.freeze([
  '<script', 'javascript:', 'data:text/html', 'eval(', 'new function', 'class:', 'jar:',
  'password=', 'secret=', 'token=', '-----begin', 'bearer ',
]);

const refuse = (code) => {
  throw new Error(code);
};
const isObject = (value) => typeof value === 'object' && value !== null && !Array.isArray(value);
const sha256 = (value) => createHash('sha256').update(value).digest('hex');

export function parseCanonicalInstant(value) {
  if (typeof value !== 'string' || !INSTANT.test(value)) return null;
  const [year, month, day] = value.slice(0, 10).split('-').map(Number);
  const [hour, minute, second] = value.slice(11, 19).split(':').map(Number);
  const time = Date.UTC(year, month - 1, day, hour, minute, second);
  if (!Number.isFinite(time)) return null;
  const date = new Date(time);
  if (date.getUTCFullYear() !== year || date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day
    || date.getUTCHours() !== hour || date.getUTCMinutes() !== minute || date.getUTCSeconds() !== second) {
    return null;
  }
  return date;
}

function closedFields(value, allowed) {
  if (!isObject(value)) refuse('INVALID_RECORD');
  for (const key of Object.keys(value)) {
    if (!allowed.includes(key)) refuse('UNKNOWN_FIELD');
  }
  for (const key of allowed) {
    if (!(key in value) || value[key] === undefined) refuse('MISSING_FIELD');
  }
}

function scanAnchorText(value) {
  if (typeof value !== 'string') return;
  if (value.length > MAX_TEXT) refuse('SIZE_LIMIT_EXCEEDED');
  const lower = value.toLowerCase();
  for (const marker of PROHIBITED) {
    if (lower.includes(marker)) refuse('UNSUPPORTED_PACKAGE_CONTENT');
  }
}

function verifyPublicKey(value, keyId) {
  if (typeof value !== 'string' || value.length === 0) refuse('TRUST_ANCHOR_INVALID');
  if (value.length > MAX_ENCODED) refuse('SIZE_LIMIT_EXCEEDED');
  const decoded = Buffer.from(value, 'base64');
  if (decoded.length === 0 || decoded.toString('base64') !== value) refuse('TRUST_ANCHOR_INVALID');
  if (sha256(decoded) !== keyId) refuse('TRUST_ANCHOR_INVALID');
  let key;
  try {
    key = createPublicKey({ key: decoded, format: 'der', type: 'spki' });
  } catch {
    refuse('TRUST_ANCHOR_INVALID');
  }
  if (!key || key.asymmetricKeyType !== 'ed25519') refuse('TRUST_ANCHOR_INVALID');
}

function validateAnchor(entry) {
  closedFields(entry, ANCHOR_FIELDS);
  for (const name of ['algorithm', 'trustLevel', 'status', 'notBefore', 'notAfter']) {
    scanAnchorText(entry[name]);
  }
  if (typeof entry.keyId !== 'string' || !KEY_ID.test(entry.keyId)) refuse('TRUST_ANCHOR_INVALID');
  if (entry.algorithm !== SIGNATURE_ALGORITHM) refuse('TRUST_ANCHOR_INVALID');
  if (!TRUST_LEVELS.includes(entry.trustLevel)) refuse('TRUST_ANCHOR_INVALID');
  if (!ANCHOR_STATUSES.includes(entry.status)) refuse('TRUST_ANCHOR_INVALID');
  const notBefore = parseCanonicalInstant(entry.notBefore);
  if (notBefore === null) refuse('TRUST_ANCHOR_INVALID');
  if (entry.notAfter !== null) {
    const notAfter = parseCanonicalInstant(entry.notAfter);
    if (notAfter === null || notAfter.getTime() < notBefore.getTime()) refuse('TRUST_ANCHOR_INVALID');
  }
  verifyPublicKey(entry.publicKey, entry.keyId);
  return {
    keyId: entry.keyId,
    algorithm: entry.algorithm,
    publicKey: entry.publicKey,
    trustLevel: entry.trustLevel,
    status: entry.status,
    notBefore: entry.notBefore,
    notAfter: entry.notAfter,
  };
}

function assertContinuousTimeline(anchors) {
  for (const level of TRUST_LEVELS) {
    const timeline = anchors
      .filter((anchor) => anchor.trustLevel === level)
      .map((anchor) => ({
        keyId: anchor.keyId,
        notBefore: parseCanonicalInstant(anchor.notBefore).getTime(),
        notAfter: anchor.notAfter === null ? null : parseCanonicalInstant(anchor.notAfter).getTime(),
      }))
      .sort((left, right) => left.notBefore - right.notBefore || left.keyId.localeCompare(right.keyId));
    let coveredUntil;
    let started = false;
    for (const entry of timeline) {
      if (started && coveredUntil !== null && entry.notBefore > coveredUntil) refuse('ROTATION_GAP');
      if (!started || coveredUntil !== null) {
        coveredUntil = entry.notAfter === null ? null : Math.max(coveredUntil ?? entry.notBefore, entry.notAfter);
      }
      started = true;
    }
  }
}

export function validateTrustAnchors(document) {
  closedFields(document, ANCHORS_ROOT_FIELDS);
  if (typeof document.trustAnchorsVersion !== 'string') refuse('INVALID_RECORD');
  if (document.trustAnchorsVersion !== ANCHORS_VERSION) refuse('ANCHORS_VERSION_UNSUPPORTED');
  if (!Array.isArray(document.anchors)) refuse('INVALID_RECORD');
  if (document.anchors.length > MAX_ANCHORS) refuse('SIZE_LIMIT_EXCEEDED');
  const anchors = [];
  const seen = new Set();
  for (const entry of document.anchors) {
    const anchor = validateAnchor(entry);
    if (seen.has(anchor.keyId)) refuse('TRUST_ANCHOR_INVALID');
    seen.add(anchor.keyId);
    anchors.push(anchor);
  }
  assertContinuousTimeline(anchors);
  const active = anchors.filter((anchor) => anchor.status === 'active').length;
  return {
    trustAnchorsVersion: ANCHORS_VERSION,
    anchors,
    active,
    revoked: anchors.length - active,
  };
}

function outsideRepository(resolved, repositoryRoot) {
  const repository = resolve(repositoryRoot);
  return resolved !== repository && !resolved.startsWith(repository + sep);
}

export function validateAnchorsFilePath(value, repositoryRoot = root) {
  if (typeof value !== 'string' || value.length === 0) refuse('ANCHORS_FILE_REQUIRED');
  if (value.length > MAX_PATH || !isAbsolute(value) || /[\r\n\0]/.test(value)) {
    refuse('ANCHORS_FILE_NOT_ABSOLUTE');
  }
  const resolved = resolve(value);
  if (outsideRepository(resolved, repositoryRoot) || resolved === resolve(repositoryRoot)) {
    refuse('ANCHORS_FILE_OUTSIDE_REPOSITORY');
  }
  if (!existsSync(resolved)) refuse('ANCHORS_FILE_MISSING');
  const stat = lstatSync(resolved);
  if (!stat.isFile() || stat.isSymbolicLink()) refuse('ANCHORS_FILE_NOT_A_FILE');
  if (!(stat.size > 0 && stat.size <= MAX_FILE)) refuse('ANCHORS_FILE_BOUNDS');
  return resolved;
}

export function validateAnchorsFile(value, repositoryRoot = root) {
  const resolved = validateAnchorsFilePath(value, repositoryRoot);
  let parsed;
  try {
    parsed = JSON.parse(readFileSync(resolved, 'utf8'));
  } catch {
    refuse('ANCHORS_INVALID_JSON');
  }
  const summary = validateTrustAnchors(parsed);
  return { ...summary, file: resolved };
}

export function parseArguments(args) {
  if (!Array.isArray(args) || args[0] !== 'validate') refuse('ARGUMENTS_INVALID');
  const parsed = { command: 'validate' };
  for (let index = 1; index < args.length; index += 2) {
    if (args[index] !== '--file' || parsed.file !== undefined || args[index + 1] === undefined) {
      refuse('ARGUMENTS_INVALID');
    }
    parsed.file = args[index + 1];
  }
  return parsed;
}

export function main(args, { repositoryRoot = root } = {}) {
  const parsed = parseArguments(args);
  const file = parsed.file === undefined ? join(resolve(repositoryRoot), ANCHORS_RELATIVE_PATH) : parsed.file;
  const result = validateAnchorsFile(file, repositoryRoot);
  return `RELEASE_TRUST_ANCHORS_VALID version=${result.trustAnchorsVersion} anchors=${result.anchors.length} `
    + `active=${result.active} revoked=${result.revoked} file=${result.file}`;
}

const invokedDirectly = process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href;

if (invokedDirectly) {
  try {
    process.stdout.write(`${main(process.argv.slice(2))}\n`);
  } catch (error) {
    const message = error instanceof Error && BOUNDED_CODE.test(error.message) ? error.message : 'INTERNAL_ERROR';
    process.stderr.write(`RELEASE_TRUST_ANCHORS_REFUSED ${message}\n`);
    process.exitCode = 2;
  }
}
