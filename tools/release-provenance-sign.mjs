const { createHash, createPrivateKey, createPublicKey, sign: cryptoSign } = process.getBuiltinModule('node:crypto');
const { existsSync, lstatSync, readFileSync, unlinkSync, writeFileSync } = process.getBuiltinModule('node:fs');
const { dirname, isAbsolute, join, resolve, sep } = process.getBuiltinModule('node:path');
const { fileURLToPath, pathToFileURL } = process.getBuiltinModule('node:url');

const root = dirname(dirname(fileURLToPath(import.meta.url)));

export const STATEMENT_VERSION = '0.1.0';
export const STATEMENT_DOMAIN = 'authority-pro/level-c/provenance-statement/0.1.0';
export const SUBJECT_DOMAIN = 'authority-pro/level-c/package-subject/0.1.0';
export const SIGNATURE_ALGORITHM = 'Ed25519';
export const TRUST_LEVELS = Object.freeze(['platform-first-party', 'approved-module-package']);
export const FACT_FIELDS = Object.freeze([
  'packageId', 'moduleVersion', 'manifestRef', 'catalogueRecordRefs', 'dependencyRefs',
  'compatibilityTupleRefs', 'uiContributionRefs', 'provenanceRef',
]);
export const REFERENCE_LIST_FIELDS = Object.freeze([
  'catalogueRecordRefs', 'dependencyRefs', 'compatibilityTupleRefs', 'uiContributionRefs',
]);
export const REQUEST_FIELDS = Object.freeze([
  'packageFacts', 'trustLevel', 'artefactDigest', 'releaseEvidenceRef', 'ownerApprovalRef', 'issuedAt',
]);
export const STATEMENT_FIELDS = Object.freeze([
  'statementVersion', 'statementRef', 'packageId', 'moduleVersion', 'trustLevel',
  'subjectDigest', 'artefactDigest', 'releaseEvidenceRef', 'ownerApprovalRef', 'keyId', 'issuedAt',
]);
export const STATEMENT_FILE = 'provenance-statement.json';
export const SIGNATURE_FILE = 'provenance-signature.json';

const SEGMENT_BUDGET = 115;
const MAX_CATALOGUE_ID_LENGTH = 128;
const MAX_TEXT = 256;
const MAX_REFERENCE = 256;
const MAX_REFS = 256;
const MAX_TOTAL = 64 * 1024;
const MAX_REQUEST = 64 * 1024;
const MAX_PRIVATE_KEY = 16 * 1024;
const MAX_OUTPUT_BYTES = 128 * 1024;

const CATALOGUE_ID = /^authority\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$/;
const EXACT_VERSION = /^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$/;
const REFERENCE = /^[A-Za-z0-9][A-Za-z0-9._:/@-]*$/;
const DIGEST = /^sha256:[0-9a-f]{64}$/;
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

export function isCatalogueId(value) {
  if (typeof value !== 'string' || value.length > MAX_CATALOGUE_ID_LENGTH || !CATALOGUE_ID.test(value)) {
    return false;
  }
  const segments = value.split('.');
  let sum = 0;
  for (let index = 1; index < segments.length; index++) sum += segments[index].length;
  return sum <= SEGMENT_BUDGET;
}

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

function boundedText(value) {
  if (typeof value !== 'string' || value.length === 0) refuse('INVALID_FIELD');
  if (value.length > MAX_TEXT) refuse('SIZE_LIMIT_EXCEEDED');
  const lower = value.toLowerCase();
  for (const marker of PROHIBITED) {
    if (lower.includes(marker)) refuse('UNSUPPORTED_PACKAGE_CONTENT');
  }
  return value;
}

function closedFields(value, allowed, required) {
  if (!isObject(value)) refuse('INVALID_RECORD');
  for (const key of Object.keys(value)) {
    if (!allowed.includes(key)) refuse('UNKNOWN_FIELD');
  }
  for (const key of required) {
    if (!(key in value) || value[key] === undefined) refuse('MISSING_FIELD');
  }
}

export function validatePackageFacts(facts) {
  closedFields(facts, FACT_FIELDS, FACT_FIELDS);
  if (!isCatalogueId(facts.packageId)) refuse('INVALID_IDENTIFIER');
  boundedText(facts.packageId);
  if (typeof facts.moduleVersion !== 'string' || !EXACT_VERSION.test(facts.moduleVersion)) refuse('INVALID_VERSION');
  boundedText(facts.moduleVersion);
  if (typeof facts.manifestRef !== 'string' || !REFERENCE.test(facts.manifestRef)) refuse('INVALID_REFERENCE');
  boundedText(facts.manifestRef);
  if (typeof facts.provenanceRef !== 'string' || !REFERENCE.test(facts.provenanceRef)) refuse('INVALID_REFERENCE');
  boundedText(facts.provenanceRef);
  let total = facts.packageId.length + facts.moduleVersion.length + facts.manifestRef.length + facts.provenanceRef.length;
  const copy = {
    packageId: facts.packageId,
    moduleVersion: facts.moduleVersion,
    manifestRef: facts.manifestRef,
    provenanceRef: facts.provenanceRef,
  };
  for (const name of REFERENCE_LIST_FIELDS) {
    const refs = facts[name];
    if (!Array.isArray(refs)) refuse('INVALID_RECORD');
    if (refs.length > MAX_REFS) refuse('SIZE_LIMIT_EXCEEDED');
    const ordered = [];
    for (const ref of refs) {
      if (typeof ref !== 'string') refuse('INVALID_RECORD');
      if (ref.length > MAX_REFERENCE) refuse('SIZE_LIMIT_EXCEEDED');
      if (!REFERENCE.test(ref)) refuse('INVALID_REFERENCE');
      boundedText(ref);
      total += ref.length;
      ordered.push(ref);
    }
    copy[name] = ordered;
  }
  if (total > MAX_TOTAL) refuse('SIZE_LIMIT_EXCEEDED');
  return copy;
}

export function validateStatement(statement) {
  closedFields(statement, STATEMENT_FIELDS, STATEMENT_FIELDS);
  boundedText(statement.statementVersion);
  if (statement.statementVersion !== STATEMENT_VERSION) refuse('INVALID_VERSION');
  for (const key of [
    'statementRef', 'packageId', 'moduleVersion', 'trustLevel', 'subjectDigest', 'artefactDigest',
    'releaseEvidenceRef', 'keyId', 'issuedAt',
  ]) {
    boundedText(statement[key]);
  }
  const approvalAbsent = statement.ownerApprovalRef === null || statement.ownerApprovalRef === '';
  if (!approvalAbsent) boundedText(statement.ownerApprovalRef);
  if (typeof statement.statementRef !== 'string' || !REFERENCE.test(statement.statementRef)) refuse('INVALID_REFERENCE');
  if (!isCatalogueId(statement.packageId)) refuse('INVALID_IDENTIFIER');
  if (typeof statement.moduleVersion !== 'string' || !EXACT_VERSION.test(statement.moduleVersion)) {
    refuse('INVALID_VERSION');
  }
  if (!TRUST_LEVELS.includes(statement.trustLevel)) refuse('INVALID_ENUM');
  if (typeof statement.subjectDigest !== 'string' || !DIGEST.test(statement.subjectDigest)) refuse('INVALID_FIELD');
  if (typeof statement.artefactDigest !== 'string' || !DIGEST.test(statement.artefactDigest)) refuse('INVALID_FIELD');
  if (typeof statement.releaseEvidenceRef !== 'string' || !REFERENCE.test(statement.releaseEvidenceRef)) {
    refuse('INVALID_REFERENCE');
  }
  if (!approvalAbsent && (typeof statement.ownerApprovalRef !== 'string'
    || !REFERENCE.test(statement.ownerApprovalRef))) {
    refuse('INVALID_REFERENCE');
  }
  if (typeof statement.keyId !== 'string' || !KEY_ID.test(statement.keyId)) refuse('INVALID_IDENTIFIER');
  if (parseCanonicalInstant(statement.issuedAt) === null) refuse('INVALID_DATE');
  return statement;
}

export function validateRequest(request, { now = new Date() } = {}) {
  closedFields(request, REQUEST_FIELDS, REQUEST_FIELDS.filter((name) => name !== 'ownerApprovalRef'));
  const facts = validatePackageFacts(request.packageFacts);
  boundedText(request.trustLevel);
  if (!TRUST_LEVELS.includes(request.trustLevel)) refuse('INVALID_ENUM');
  boundedText(request.artefactDigest);
  if (!DIGEST.test(request.artefactDigest)) refuse('INVALID_FIELD');
  boundedText(request.releaseEvidenceRef);
  if (!REFERENCE.test(request.releaseEvidenceRef)) refuse('INVALID_REFERENCE');
  const approvalAbsent = request.ownerApprovalRef === null
    || request.ownerApprovalRef === undefined || request.ownerApprovalRef === '';
  if (!approvalAbsent) {
    boundedText(request.ownerApprovalRef);
    if (!REFERENCE.test(request.ownerApprovalRef)) refuse('INVALID_REFERENCE');
  }
  if (request.trustLevel === 'approved-module-package' && approvalAbsent) {
    refuse('OWNER_APPROVAL_REF_REQUIRED');
  }
  const issuedAt = parseCanonicalInstant(request.issuedAt);
  if (issuedAt === null) refuse('INVALID_DATE');
  if (!(now instanceof Date) || !Number.isFinite(now.getTime())) refuse('INVALID_FIELD');
  if (issuedAt.getTime() > now.getTime()) refuse('STATEMENT_DATE_FUTURE');
  return {
    facts,
    trustLevel: request.trustLevel,
    artefactDigest: request.artefactDigest,
    releaseEvidenceRef: request.releaseEvidenceRef,
    ownerApprovalRef: approvalAbsent ? null : request.ownerApprovalRef,
    issuedAt: request.issuedAt,
  };
}

function field(value) {
  const bytes = Buffer.from(value === null || value === undefined ? '' : String(value), 'utf8');
  const prefix = Buffer.alloc(4);
  prefix.writeUInt32BE(bytes.length, 0);
  return Buffer.concat([prefix, bytes]);
}

function count(value) {
  const buffer = Buffer.alloc(4);
  buffer.writeUInt32BE(value, 0);
  return buffer;
}

export function subjectDigest(facts) {
  const copy = validatePackageFacts(facts);
  const parts = [field(SUBJECT_DOMAIN), field(copy.packageId), field(copy.moduleVersion), field(copy.manifestRef)];
  for (const name of REFERENCE_LIST_FIELDS) {
    const ordered = [...copy[name]].sort();
    parts.push(count(ordered.length));
    for (const ref of ordered) parts.push(field(ref));
  }
  return `sha256:${sha256(Buffer.concat(parts))}`;
}

export function statementPayload(statement) {
  validateStatement(statement);
  return Buffer.concat([
    field(STATEMENT_DOMAIN),
    field(statement.statementVersion),
    field(statement.statementRef),
    field(statement.packageId),
    field(statement.moduleVersion),
    field(statement.trustLevel),
    field(statement.subjectDigest),
    field(statement.artefactDigest),
    field(statement.releaseEvidenceRef),
    field(statement.ownerApprovalRef),
    field(statement.keyId),
    field(statement.issuedAt),
  ]);
}

function outsideRepository(resolved, repositoryRoot) {
  const repository = resolve(repositoryRoot);
  return resolved !== repository && !resolved.startsWith(repository + sep);
}

export function validatePrivateKeyPath(value, repositoryRoot = root) {
  if (typeof value !== 'string') refuse('PRIVATE_KEY_REQUIRED');
  if (!(value.length > 0 && value.length <= 1024 && isAbsolute(value))) refuse('PRIVATE_KEY_NOT_ABSOLUTE');
  if (/[\r\n\0]/.test(value)) refuse('PRIVATE_KEY_INVALID');
  const resolved = resolve(value);
  if (!outsideRepository(resolved, repositoryRoot)) refuse('PRIVATE_KEY_INSIDE_REPOSITORY');
  if (!existsSync(resolved)) refuse('PRIVATE_KEY_MISSING');
  const stat = lstatSync(resolved);
  if (!stat.isFile() || stat.isSymbolicLink()) refuse('PRIVATE_KEY_NOT_A_FILE');
  if (!(stat.size > 0 && stat.size <= MAX_PRIVATE_KEY)) refuse('PRIVATE_KEY_BOUNDS');
  return resolved;
}

export function loadPrivateKey(file, repositoryRoot = root) {
  const resolved = validatePrivateKeyPath(file, repositoryRoot);
  let key;
  try {
    key = createPrivateKey(readFileSync(resolved));
  } catch {
    refuse('PRIVATE_KEY_UNREADABLE');
  }
  if (!key || key.type !== 'private' || key.asymmetricKeyType !== 'ed25519') refuse('KEY_ALGORITHM');
  return key;
}

export function keyIdOf(publicKey) {
  return sha256(publicKey.export({ type: 'spki', format: 'der' }));
}

export function signingRequest(request, privateKey, { now = new Date() } = {}) {
  const normalized = validateRequest(request, { now });
  if (!(privateKey instanceof Object) || privateKey.type !== 'private'
    || privateKey.asymmetricKeyType !== 'ed25519') {
    refuse('KEY_ALGORITHM');
  }
  const publicKey = createPublicKey(privateKey);
  if (publicKey.asymmetricKeyType !== 'ed25519') refuse('KEY_ALGORITHM');
  const statement = {
    statementVersion: STATEMENT_VERSION,
    statementRef: normalized.facts.provenanceRef,
    packageId: normalized.facts.packageId,
    moduleVersion: normalized.facts.moduleVersion,
    trustLevel: normalized.trustLevel,
    subjectDigest: subjectDigest(normalized.facts),
    artefactDigest: normalized.artefactDigest,
    releaseEvidenceRef: normalized.releaseEvidenceRef,
    ownerApprovalRef: normalized.ownerApprovalRef,
    keyId: keyIdOf(publicKey),
    issuedAt: normalized.issuedAt,
  };
  const payload = statementPayload(statement);
  const signature = cryptoSign(null, payload, privateKey);
  if (signature.length !== 64) refuse('SIGNATURE_ENCODING');
  return {
    statement,
    signature: { algorithm: SIGNATURE_ALGORITHM, value: signature.toString('base64') },
  };
}

export function validateOutputDirectory(value) {
  if (typeof value !== 'string' || value.length === 0) refuse('OUTPUT_DIR_REQUIRED');
  if (value.length > 1024 || !isAbsolute(value) || /[\r\n\0]/.test(value)) refuse('OUTPUT_DIR_NOT_ABSOLUTE');
  const resolved = resolve(value);
  if (!existsSync(resolved)) refuse('OUTPUT_DIR_MISSING');
  const stat = lstatSync(resolved);
  if (!stat.isDirectory() || stat.isSymbolicLink()) refuse('OUTPUT_DIR_NOT_A_DIRECTORY');
  return resolved;
}

export function writeEvidence(outDir, signed) {
  const directory = validateOutputDirectory(outDir);
  const statementFile = join(directory, STATEMENT_FILE);
  const signatureFile = join(directory, SIGNATURE_FILE);
  if (existsSync(statementFile) || existsSync(signatureFile)) refuse('OUTPUT_EXISTS');
  const statementText = `${JSON.stringify(signed.statement, null, 2)}\n`;
  const signatureText = `${JSON.stringify(signed.signature, null, 2)}\n`;
  if (Buffer.byteLength(statementText) + Buffer.byteLength(signatureText) > MAX_OUTPUT_BYTES) {
    refuse('SIZE_LIMIT_EXCEEDED');
  }
  writeFileSync(statementFile, statementText, { flag: 'wx' });
  try {
    writeFileSync(signatureFile, signatureText, { flag: 'wx' });
  } catch (error) {
    try {
      unlinkSync(statementFile);
    } catch {
      refuse('OUTPUT_WRITE_FAILED');
    }
    refuse(error && error.code === 'EEXIST' ? 'OUTPUT_EXISTS' : 'OUTPUT_WRITE_FAILED');
  }
  return { statementFile, signatureFile };
}

export function parseArguments(args) {
  if (!Array.isArray(args) || args[0] !== 'sign') refuse('ARGUMENTS_INVALID');
  const names = { '--request': 'request', '--private-key': 'privateKey', '--out-dir': 'outDir' };
  const parsed = { command: 'sign' };
  for (let index = 1; index < args.length; index += 2) {
    const flag = args[index];
    if (!Object.hasOwn(names, flag)) refuse('ARGUMENTS_INVALID');
    const key = names[flag];
    if (parsed[key] !== undefined || args[index + 1] === undefined) refuse('ARGUMENTS_INVALID');
    parsed[key] = args[index + 1];
  }
  if (parsed.request === undefined || parsed.privateKey === undefined || parsed.outDir === undefined) {
    refuse('ARGUMENTS_INVALID');
  }
  return parsed;
}

function readRequestFile(value) {
  if (typeof value !== 'string' || value.length === 0) refuse('REQUEST_MISSING');
  if (value.length > 1024 || !isAbsolute(value) || /[\r\n\0]/.test(value)) refuse('REQUEST_NOT_ABSOLUTE');
  const resolved = resolve(value);
  if (!existsSync(resolved)) refuse('REQUEST_MISSING');
  const stat = lstatSync(resolved);
  if (!stat.isFile() || stat.isSymbolicLink()) refuse('REQUEST_NOT_A_FILE');
  if (!(stat.size > 0 && stat.size <= MAX_REQUEST)) refuse('REQUEST_BOUNDS');
  let parsed;
  try {
    parsed = JSON.parse(readFileSync(resolved, 'utf8'));
  } catch {
    refuse('REQUEST_INVALID');
  }
  if (!isObject(parsed)) refuse('REQUEST_INVALID');
  return parsed;
}

export function main(args, { env = process.env, repositoryRoot = root, now = new Date() } = {}) {
  if (env && env.CI) refuse('CI_SIGNING_REFUSED');
  const parsed = parseArguments(args);
  const request = readRequestFile(parsed.request);
  const privateKey = loadPrivateKey(parsed.privateKey, repositoryRoot);
  const signed = signingRequest(request, privateKey, { now });
  const files = writeEvidence(parsed.outDir, signed);
  return `RELEASE_PROVENANCE_SIGNED packageId=${signed.statement.packageId} keyId=${signed.statement.keyId} `
    + `trustLevel=${signed.statement.trustLevel} statement=${files.statementFile} signature=${files.signatureFile}`;
}

const invokedDirectly = process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href;

if (invokedDirectly) {
  try {
    process.stdout.write(`${main(process.argv.slice(2))}\n`);
  } catch (error) {
    const message = error instanceof Error && BOUNDED_CODE.test(error.message) ? error.message : 'INTERNAL_ERROR';
    process.stderr.write(`RELEASE_PROVENANCE_REFUSED ${message}\n`);
    process.exitCode = 2;
  }
}
