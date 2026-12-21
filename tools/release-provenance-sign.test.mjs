import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { createPublicKey, generateKeyPairSync, verify as cryptoVerify } from 'node:crypto';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import {
  FACT_FIELDS, REQUEST_FIELDS, SIGNATURE_ALGORITHM, SIGNATURE_FILE, STATEMENT_DOMAIN, STATEMENT_FIELDS,
  STATEMENT_FILE, STATEMENT_VERSION, SUBJECT_DOMAIN, TRUST_LEVELS, isCatalogueId, keyIdOf, loadPrivateKey,
  main, parseArguments, parseCanonicalInstant, signingRequest, statementPayload, subjectDigest,
  validatePackageFacts, validatePrivateKeyPath, validateRequest, validateStatement, writeEvidence,
} from './release-provenance-sign.mjs';

const REPO_ROOT = resolve(fileURLToPath(new URL('..', import.meta.url)));
const TOOL = join(REPO_ROOT, 'tools', 'release-provenance-sign.mjs');
const VECTORS = join(
  REPO_ROOT, 'backend', 'src', 'test', 'resources', 'authority-pro', 'release-provenance-vectors',
);
const PACKAGE = 'authority.f01.platform.runtime.package';
const ALPHA = 'authority.f01.platform.runtime.alpha';
const BETA = 'authority.f01.platform.runtime.beta';
const TUPLE_REF = 'authority.f01.platform.runtime.alpha@0.1.0/1.0.0/0.1.0/0.1.0/0.1.0/none';
const ARTEFACT = `sha256:${'ab'.repeat(32)}`;
const ISSUED_AT = '2026-12-21T08:00:00Z';
const NOW = new Date('2026-12-21T12:00:00Z');

function refuses(fn, code) {
  assert.throws(fn, (error) => error instanceof Error && error.message === code, `expected ${code}`);
}

function tempDir(t) {
  const dir = mkdtempSync(join(tmpdir(), 'authority-p3-'));
  t.after(() => rmSync(dir, { recursive: true, force: true }));
  return dir;
}

function request(patch = {}) {
  const base = {
    packageFacts: {
      packageId: PACKAGE,
      moduleVersion: '0.1.0',
      manifestRef: 'runtime',
      catalogueRecordRefs: [BETA, ALPHA],
      dependencyRefs: [`${ALPHA}@0.1.0`],
      compatibilityTupleRefs: [TUPLE_REF],
      uiContributionRefs: ['platform.inventory'],
      provenanceRef: 'release:2026-12-21',
    },
    trustLevel: 'platform-first-party',
    artefactDigest: ARTEFACT,
    releaseEvidenceRef: 'evidence:release/2026-12-21',
    ownerApprovalRef: null,
    issuedAt: ISSUED_AT,
  };
  const merged = { ...base, ...patch };
  merged.packageFacts = { ...base.packageFacts, ...(patch.packageFacts ?? {}) };
  return merged;
}

function oracleField(value) {
  const bytes = Buffer.from(value === null || value === undefined ? '' : value, 'utf8');
  const header = Buffer.alloc(4);
  header.writeUInt32BE(bytes.length, 0);
  return Buffer.concat([header, bytes]);
}

function oracleCount(value) {
  const buffer = Buffer.alloc(4);
  buffer.writeUInt32BE(value, 0);
  return buffer;
}

function oracleStatementPayload(statement) {
  return Buffer.concat([
    oracleField(STATEMENT_DOMAIN),
    oracleField(statement.statementVersion),
    oracleField(statement.statementRef),
    oracleField(statement.packageId),
    oracleField(statement.moduleVersion),
    oracleField(statement.trustLevel),
    oracleField(statement.subjectDigest),
    oracleField(statement.artefactDigest),
    oracleField(statement.releaseEvidenceRef),
    oracleField(statement.ownerApprovalRef),
    oracleField(statement.keyId),
    oracleField(statement.issuedAt),
  ]);
}

function oracleSubjectDigest(facts) {
  const parts = [
    oracleField(SUBJECT_DOMAIN),
    oracleField(facts.packageId),
    oracleField(facts.moduleVersion),
    oracleField(facts.manifestRef),
  ];
  for (const name of ['catalogueRecordRefs', 'dependencyRefs', 'compatibilityTupleRefs', 'uiContributionRefs']) {
    const refs = [...facts[name]].sort();
    parts.push(oracleCount(refs.length));
    for (const ref of refs) parts.push(oracleField(ref));
  }
  const { createHash } = process.getBuiltinModule('node:crypto');
  return `sha256:${createHash('sha256').update(Buffer.concat(parts)).digest('hex')}`;
}

test('P3 — statement payload and subject digest match the decision 4 length-prefixed encoding', () => {
  const pair = generateKeyPairSync('ed25519');
  const signed = signingRequest(request(), pair.privateKey, { now: NOW });
  const payload = statementPayload(signed.statement);
  assert.deepEqual(payload, oracleStatementPayload(signed.statement));
  assert.equal(payload.readUInt32BE(0), Buffer.byteLength(STATEMENT_DOMAIN, 'utf8'));
  assert.equal(payload.subarray(4, 4 + Buffer.byteLength(STATEMENT_DOMAIN)).toString('utf8'), STATEMENT_DOMAIN);

  const digest = subjectDigest(request().packageFacts);
  assert.equal(digest, oracleSubjectDigest(request().packageFacts));
  assert.equal(signed.statement.subjectDigest, digest);
  assert.match(digest, /^sha256:[0-9a-f]{64}$/);

  const sorted = request();
  sorted.packageFacts.catalogueRecordRefs = [ALPHA, BETA];
  assert.equal(subjectDigest(sorted.packageFacts), digest);

  const other = request({ packageFacts: { uiContributionRefs: ['platform.inventory', 'platform.audit'] } });
  assert.notEqual(subjectDigest(other.packageFacts), digest);
});

test('P3 — a platform-first-party request yields a deterministic detached Ed25519 signature', () => {
  const pair = generateKeyPairSync('ed25519');
  const input = request();
  const snapshot = JSON.stringify(input);
  const signed = signingRequest(input, pair.privateKey, { now: NOW });
  assert.equal(JSON.stringify(input), snapshot);
  assert.deepEqual(signed.statement, {
    statementVersion: STATEMENT_VERSION,
    statementRef: 'release:2026-12-21',
    packageId: PACKAGE,
    moduleVersion: '0.1.0',
    trustLevel: 'platform-first-party',
    subjectDigest: subjectDigest(input.packageFacts),
    artefactDigest: ARTEFACT,
    releaseEvidenceRef: 'evidence:release/2026-12-21',
    ownerApprovalRef: null,
    keyId: keyIdOf(pair.publicKey),
    issuedAt: ISSUED_AT,
  });
  assert.equal(signed.statement.keyId, keyIdOf(pair.publicKey));
  assert.deepEqual(Object.keys(signed.statement), STATEMENT_FIELDS);
  assert.equal(signed.signature.algorithm, SIGNATURE_ALGORITHM);
  const signatureBytes = Buffer.from(signed.signature.value, 'base64');
  assert.equal(signatureBytes.length, 64);
  assert.equal(signatureBytes.toString('base64'), signed.signature.value);
  assert.equal(cryptoVerify(null, statementPayload(signed.statement), pair.publicKey, signatureBytes), true);
  const again = signingRequest(request(), pair.privateKey, { now: NOW });
  assert.deepEqual(again, signed);
  const otherKey = signingRequest(request(), generateKeyPairSync('ed25519').privateKey, { now: NOW });
  assert.notEqual(otherKey.signature.value, signed.signature.value);
  assert.notEqual(otherKey.statement.keyId, signed.statement.keyId);
});

test('P3 — an approved-module-package request requires an owner approval reference', () => {
  const pair = generateKeyPairSync('ed25519');
  refuses(() => signingRequest(request({ trustLevel: 'approved-module-package' }), pair.privateKey, { now: NOW }),
    'OWNER_APPROVAL_REF_REQUIRED');
  refuses(() => signingRequest(request({ trustLevel: 'approved-module-package', ownerApprovalRef: '' }),
    pair.privateKey, { now: NOW }), 'OWNER_APPROVAL_REF_REQUIRED');
  const missing = request({ trustLevel: 'approved-module-package' });
  delete missing.ownerApprovalRef;
  refuses(() => signingRequest(missing, pair.privateKey, { now: NOW }), 'OWNER_APPROVAL_REF_REQUIRED');
  const approved = signingRequest(request({
    trustLevel: 'approved-module-package', ownerApprovalRef: 'approval:2026-12-21/001',
  }), pair.privateKey, { now: NOW });
  assert.equal(approved.statement.trustLevel, 'approved-module-package');
  assert.equal(approved.statement.ownerApprovalRef, 'approval:2026-12-21/001');
  assert.equal(cryptoVerify(
    null, statementPayload(approved.statement), pair.publicKey, Buffer.from(approved.signature.value, 'base64'),
  ), true);
  const firstPartyWithApproval = signingRequest(request({ ownerApprovalRef: 'approval:2026-12-21/001' }),
    pair.privateKey, { now: NOW });
  assert.equal(firstPartyWithApproval.statement.ownerApprovalRef, 'approval:2026-12-21/001');
  refuses(() => signingRequest(request({ trustLevel: 'third-party' }), pair.privateKey, { now: NOW }), 'INVALID_ENUM');
  refuses(() => signingRequest(request({ trustLevel: 'platform-first-party' }), pair.publicKey, { now: NOW }),
    'KEY_ALGORITHM');
  const ec = generateKeyPairSync('ec', { namedCurve: 'P-256' });
  refuses(() => signingRequest(request(), ec.privateKey, { now: NOW }), 'KEY_ALGORITHM');
  assert.deepEqual(TRUST_LEVELS, ['platform-first-party', 'approved-module-package']);
});

test('P3 — malformed, incomplete or unknown-shaped requests are refused with bounded codes', () => {
  const pair = generateKeyPairSync('ed25519');
  const sign = (value) => signingRequest(value, pair.privateKey, { now: NOW });
  refuses(() => sign({ ...request(), extra: 'x' }), 'UNKNOWN_FIELD');
  refuses(() => sign({ ...request(), packageFacts: { ...request().packageFacts, extra: 'x' } }), 'UNKNOWN_FIELD');
  refuses(() => sign(null), 'INVALID_RECORD');
  refuses(() => sign([]), 'INVALID_RECORD');
  const noFacts = request();
  delete noFacts.packageFacts;
  refuses(() => sign(noFacts), 'MISSING_FIELD');
  refuses(() => sign(request({ trustLevel: undefined })), 'MISSING_FIELD');
  const noVersion = request();
  noVersion.packageFacts.moduleVersion = undefined;
  refuses(() => sign(noVersion), 'MISSING_FIELD');
  refuses(() => sign(request({ packageFacts: { packageId: 'authority.f01.platform.runtime' } })), 'INVALID_IDENTIFIER');
  refuses(() => sign(request({ packageFacts: { packageId: 'authority.F01.platform.runtime.package' } })),
    'INVALID_IDENTIFIER');
  refuses(() => sign(request({ packageFacts: { packageId: `${'authority.'}${'a'.repeat(120)}.b.c.d` } })),
    'INVALID_IDENTIFIER');
  assert.equal(isCatalogueId(PACKAGE), true);
  assert.equal(isCatalogueId('authority.f01.platform.runtime'), false);
  refuses(() => sign(request({ packageFacts: { moduleVersion: '01.0.0' } })), 'INVALID_VERSION');
  refuses(() => sign(request({ packageFacts: { moduleVersion: '0.1' } })), 'INVALID_VERSION');
  refuses(() => sign(request({ artefactDigest: 'md5:abc' })), 'INVALID_FIELD');
  refuses(() => sign(request({ artefactDigest: `sha256:${'AB'.repeat(32)}` })), 'INVALID_FIELD');
  refuses(() => sign(request({ releaseEvidenceRef: '-leading' })), 'INVALID_REFERENCE');
  refuses(() => sign(request({ releaseEvidenceRef: 'has space' })), 'INVALID_REFERENCE');
  refuses(() => sign(request({ ownerApprovalRef: 'approval with space' })), 'INVALID_REFERENCE');
  refuses(() => sign(request({ packageFacts: { manifestRef: '   ' } })), 'INVALID_REFERENCE');
  refuses(() => sign(request({ packageFacts: { provenanceRef: '' } })), 'INVALID_REFERENCE');
  refuses(() => sign(request({ packageFacts: { catalogueRecordRefs: 'not-a-list' } })), 'INVALID_RECORD');
  refuses(() => sign(request({ packageFacts: { catalogueRecordRefs: [null] } })), 'INVALID_RECORD');
  refuses(() => sign(request({ packageFacts: { dependencyRefs: [42] } })), 'INVALID_RECORD');
  refuses(() => sign(request({ packageFacts: { compatibilityTupleRefs: ['bad ref'] } })), 'INVALID_REFERENCE');
  assert.equal(validateRequest(request(), { now: NOW }).ownerApprovalRef, null);
  assert.equal(validatePackageFacts(request().packageFacts).catalogueRecordRefs.length, 2);
  refuses(() => validateStatement({ ...sign(request()).statement, statementVersion: '0.2.0' }), 'INVALID_VERSION');
  refuses(() => validateStatement({ ...sign(request()).statement, subjectDigest: 'sha256:short' }), 'INVALID_FIELD');
  refuses(() => validateStatement({ ...sign(request()).statement, keyId: 'ABC' }), 'INVALID_IDENTIFIER');
  const noKeyField = sign(request()).statement;
  delete noKeyField.keyId;
  refuses(() => validateStatement(noKeyField), 'MISSING_FIELD');
  assert.deepEqual(FACT_FIELDS.length, 8);
  assert.equal(REQUEST_FIELDS.includes('ownerApprovalRef'), true);
});

test('P3 — non-canonical or future issue dates are refused', () => {
  const pair = generateKeyPairSync('ed25519');
  for (const issuedAt of [
    '2026-12-21T08:00:00.000Z', '2026-12-21T08:00:00+00:00', '2026-12-21 08:00:00Z', '2026-02-30T08:00:00Z',
    '2026-12-21T24:00:00Z', '2026-12-21T23:59:60Z', '2026-12-21', '2026-12-21t08:00:00z', null, 12345,
  ]) {
    refuses(() => signingRequest(request({ issuedAt }), pair.privateKey, { now: NOW }), 'INVALID_DATE');
    assert.equal(parseCanonicalInstant(issuedAt), null);
  }
  refuses(() => signingRequest(request({ issuedAt: '2026-12-21T12:00:01Z' }), pair.privateKey, { now: NOW }),
    'STATEMENT_DATE_FUTURE');
  const equal = signingRequest(request({ issuedAt: '2026-12-21T12:00:00Z' }), pair.privateKey, { now: NOW });
  assert.equal(equal.statement.issuedAt, '2026-12-21T12:00:00Z');
  assert.equal(parseCanonicalInstant('2026-02-28T23:59:59Z').toISOString(), '2026-02-28T23:59:59.000Z');
});

test('P3 — prohibited content and oversized values are refused', () => {
  const pair = generateKeyPairSync('ed25519');
  const sign = (value) => signingRequest(value, pair.privateKey, { now: NOW });
  for (const marker of ['javascript:alert', 'JAVASCRIPT:alert', 'data:text/html', 'class:foo', 'jar:file']) {
    refuses(() => sign(request({ packageFacts: { uiContributionRefs: ['platform.inventory', marker] } })),
      'UNSUPPORTED_PACKAGE_CONTENT');
  }
  refuses(() => sign(request({ packageFacts: { provenanceRef: 'class:secret' } })), 'UNSUPPORTED_PACKAGE_CONTENT');
  for (const marker of ['<script>x', 'eval(x)', 'new function()', 'password=x', '-----BEGIN', 'bearer x']) {
    refuses(() => sign(request({ packageFacts: { manifestRef: marker } })), 'INVALID_REFERENCE');
  }
  refuses(() => sign(request({ packageFacts: { uiContributionRefs: ['x'.repeat(300)] } })), 'SIZE_LIMIT_EXCEEDED');
  refuses(() => sign(request({ releaseEvidenceRef: 'e'.repeat(257) })), 'SIZE_LIMIT_EXCEEDED');
  refuses(() => sign(request({ packageFacts: { dependencyRefs: Array.from({ length: 257 }, (_, i) => `dep:${i}`) } })),
    'SIZE_LIMIT_EXCEEDED');
  const heavy = Array.from({ length: 256 }, (_, index) => `dep:${`${index}`.padStart(4, '0')}${'x'.repeat(248)}`);
  refuses(() => sign(request({ packageFacts: { dependencyRefs: heavy } })), 'SIZE_LIMIT_EXCEEDED');
});

test('P3 — the private key must be an Ed25519 key read from an absolute path outside the repository', (t) => {
  const dir = tempDir(t);
  const pair = generateKeyPairSync('ed25519');
  const keyFile = join(dir, 'ed25519.pem');
  writeFileSync(keyFile, pair.privateKey.export({ type: 'pkcs8', format: 'pem' }));
  refuses(() => validatePrivateKeyPath('relative/key.pem', REPO_ROOT), 'PRIVATE_KEY_NOT_ABSOLUTE');
  refuses(() => validatePrivateKeyPath(join(REPO_ROOT, 'tmp', 'key.pem'), REPO_ROOT), 'PRIVATE_KEY_INSIDE_REPOSITORY');
  refuses(() => validatePrivateKeyPath(REPO_ROOT, REPO_ROOT), 'PRIVATE_KEY_INSIDE_REPOSITORY');
  refuses(() => validatePrivateKeyPath(null, REPO_ROOT), 'PRIVATE_KEY_REQUIRED');
  refuses(() => validatePrivateKeyPath(`${keyFile}\n`, REPO_ROOT), 'PRIVATE_KEY_INVALID');
  refuses(() => validatePrivateKeyPath(join(dir, 'missing.pem'), REPO_ROOT), 'PRIVATE_KEY_MISSING');
  refuses(() => validatePrivateKeyPath(dir, REPO_ROOT), 'PRIVATE_KEY_NOT_A_FILE');
  const empty = join(dir, 'empty.pem');
  writeFileSync(empty, '');
  refuses(() => validatePrivateKeyPath(empty, REPO_ROOT), 'PRIVATE_KEY_BOUNDS');
  const garbage = join(dir, 'garbage.pem');
  writeFileSync(garbage, 'not a key');
  refuses(() => loadPrivateKey(garbage, REPO_ROOT), 'PRIVATE_KEY_UNREADABLE');
  const ec = generateKeyPairSync('ec', { namedCurve: 'P-256' });
  const ecFile = join(dir, 'ec.pem');
  writeFileSync(ecFile, ec.privateKey.export({ type: 'pkcs8', format: 'pem' }));
  refuses(() => loadPrivateKey(ecFile, REPO_ROOT), 'KEY_ALGORITHM');
  assert.equal(loadPrivateKey(keyFile, REPO_ROOT).asymmetricKeyType, 'ed25519');
});

test('P3 — evidence is written as two separate witness files and never overwritten', (t) => {
  const dir = tempDir(t);
  const pair = generateKeyPairSync('ed25519');
  const signed = signingRequest(request(), pair.privateKey, { now: NOW });
  const files = writeEvidence(dir, signed);
  assert.equal(files.statementFile, join(dir, STATEMENT_FILE));
  assert.equal(files.signatureFile, join(dir, SIGNATURE_FILE));
  assert.deepEqual(JSON.parse(readFileSync(files.statementFile, 'utf8')), signed.statement);
  assert.deepEqual(JSON.parse(readFileSync(files.signatureFile, 'utf8')), signed.signature);
  refuses(() => writeEvidence(dir, signed), 'OUTPUT_EXISTS');
  const onlySignature = join(dir, 'partial');
  mkdirSync(onlySignature);
  writeFileSync(join(onlySignature, SIGNATURE_FILE), '{}\n');
  refuses(() => writeEvidence(onlySignature, signed), 'OUTPUT_EXISTS');
  assert.equal(existsSync(join(onlySignature, STATEMENT_FILE)), false);
  refuses(() => writeEvidence(join(dir, 'missing'), signed), 'OUTPUT_DIR_MISSING');
  refuses(() => writeEvidence('relative-dir', signed), 'OUTPUT_DIR_NOT_ABSOLUTE');
  refuses(() => writeEvidence(files.statementFile, signed), 'OUTPUT_DIR_NOT_A_DIRECTORY');
  refuses(() => writeEvidence('', signed), 'OUTPUT_DIR_REQUIRED');
});

test('P3 — arguments are closed to sign with request, private key and output directory', () => {
  const ok = parseArguments([
    'sign', '--request', 'C:/r.json', '--private-key', 'C:/k.pem', '--out-dir', 'C:/out',
  ]);
  assert.deepEqual(ok, { command: 'sign', request: 'C:/r.json', privateKey: 'C:/k.pem', outDir: 'C:/out' });
  refuses(() => parseArguments([]), 'ARGUMENTS_INVALID');
  refuses(() => parseArguments(['verify', '--request', 'a', '--private-key', 'b', '--out-dir', 'c']),
    'ARGUMENTS_INVALID');
  refuses(() => parseArguments(['sign', '--request', 'a', '--private-key', 'b']), 'ARGUMENTS_INVALID');
  refuses(() => parseArguments(['sign', '--request', 'a', '--private-key', 'b', '--out-dir']), 'ARGUMENTS_INVALID');
  refuses(() => parseArguments(['sign', '--request', 'a', '--request', 'b', '--private-key', 'c', '--out-dir', 'd']),
    'ARGUMENTS_INVALID');
  refuses(() => parseArguments(['sign', '--request', 'a', '--private-key', 'b', '--out-dir', 'c', '--force', '1']),
    'ARGUMENTS_INVALID');
});

test('P3 — main signs offline, refuses under CI and never prints key or signature material', (t) => {
  const dir = tempDir(t);
  const pair = generateKeyPairSync('ed25519');
  const keyPem = pair.privateKey.export({ type: 'pkcs8', format: 'pem' });
  const keyFile = join(dir, 'ephemeral-ed25519.pem');
  writeFileSync(keyFile, keyPem);
  const requestFile = join(dir, 'request.json');
  writeFileSync(requestFile, `${JSON.stringify(request({ ownerApprovalRef: 'approval:2026-12-21/001' }), null, 2)}\n`);
  const outDir = join(dir, 'evidence');
  mkdirSync(outDir);
  const args = ['sign', '--request', requestFile, '--private-key', keyFile, '--out-dir', outDir];

  refuses(() => main(args, { env: { CI: 'true' }, now: NOW }), 'CI_SIGNING_REFUSED');
  refuses(() => main(args, { env: { CI: '1' }, now: NOW }), 'CI_SIGNING_REFUSED');
  assert.equal(existsSync(join(outDir, STATEMENT_FILE)), false);

  const line = main(args, { env: {}, now: NOW });
  const statement = JSON.parse(readFileSync(join(outDir, STATEMENT_FILE), 'utf8'));
  const signature = JSON.parse(readFileSync(join(outDir, SIGNATURE_FILE), 'utf8'));
  assert.equal(
    line,
    `RELEASE_PROVENANCE_SIGNED packageId=${PACKAGE} keyId=${keyIdOf(pair.publicKey)} `
    + `trustLevel=platform-first-party statement=${join(outDir, STATEMENT_FILE)} signature=${join(outDir, SIGNATURE_FILE)}`,
  );
  assert.equal(line.includes(signature.value), false);
  assert.equal(line.includes('PRIVATE KEY'), false);
  const keyBody = keyPem.split('\n')[1];
  for (const file of [join(outDir, STATEMENT_FILE), join(outDir, SIGNATURE_FILE)]) {
    const raw = readFileSync(file, 'utf8');
    assert.equal(raw.includes('PRIVATE KEY'), false);
    assert.equal(raw.includes(keyBody), false);
  }
  assert.equal(cryptoVerify(null, statementPayload(statement), pair.publicKey,
    Buffer.from(signature.value, 'base64')), true);

  const env = { ...process.env };
  delete env.CI;
  const ciRefused = spawnSync(process.execPath, [TOOL, ...args], {
    encoding: 'utf8', env: { ...process.env, CI: 'true' },
  });
  assert.equal(ciRefused.status, 2);
  assert.equal(ciRefused.stdout, '');
  assert.equal(ciRefused.stderr.trim(), 'RELEASE_PROVENANCE_REFUSED CI_SIGNING_REFUSED');

  const cliOut = join(dir, 'cli-evidence');
  mkdirSync(cliOut);
  const cli = spawnSync(process.execPath, [
    TOOL, 'sign', '--request', requestFile, '--private-key', keyFile, '--out-dir', cliOut,
  ], { encoding: 'utf8', env });
  assert.equal(cli.status, 0, cli.stderr);
  assert.match(cli.stdout, /^RELEASE_PROVENANCE_SIGNED packageId=\S+ keyId=[0-9a-f]{64} trustLevel=\S+ statement=.+ signature=.+\n$/);
  const cliSignature = JSON.parse(readFileSync(join(cliOut, SIGNATURE_FILE), 'utf8'));
  assert.equal(cli.stdout.includes(cliSignature.value), false);
  assert.equal(cli.stdout.includes('ephemeral-ed25519'), false);
  assert.equal(cli.stdout.includes(keyBody), false);

  const refused = spawnSync(process.execPath, [
    TOOL, 'sign', '--request', requestFile, '--private-key', 'relative.pem', '--out-dir', cliOut,
  ], { encoding: 'utf8', env });
  assert.equal(refused.status, 2);
  assert.equal(refused.stderr.trim(), 'RELEASE_PROVENANCE_REFUSED PRIVATE_KEY_NOT_ABSOLUTE');
  assert.equal(refused.stderr.includes('relative.pem'), false);
  const unknown = spawnSync(process.execPath, [TOOL, 'sign', '--request', requestFile, '--private-key', keyFile,
    '--out-dir', join(dir, 'absent')], { encoding: 'utf8', env });
  assert.equal(unknown.status, 2);
  assert.equal(unknown.stderr.trim(), 'RELEASE_PROVENANCE_REFUSED OUTPUT_DIR_MISSING');
});

test('P3 — the tool source is import-free and independent from production sources', () => {
  const source = readFileSync(TOOL, 'utf8');
  assert.equal(/^\s*import\s/m.test(source), false);
  assert.equal(source.includes('import('), false);
  assert.equal(/\brequire\s*\(/.test(source), false);
  assert.equal(source.includes('new Function'), false);
  assert.equal(source.includes("process.getBuiltinModule('node:crypto')"), true);
  assert.equal(source.includes("process.getBuiltinModule('node:fs')"), true);
  assert.equal(source.includes("process.getBuiltinModule('node:path')"), true);
});

test('P3 — committed drift vectors hold public material only and verify under the tool encoding', () => {
  const names = ['platform-first-party', 'approved-module-package'];
  for (const name of names) {
    const file = join(VECTORS, `${name}.json`);
    const raw = readFileSync(file, 'utf8');
    assert.equal(raw.includes('PRIVATE KEY'), false);
    assert.equal(raw.toLowerCase().includes('privatekey'), false);
    assert.equal(raw.includes('"private'), false);
    const vector = JSON.parse(raw);
    assert.equal(vector.trustLevel, name);
    assert.equal(vector.anchor.algorithm, 'Ed25519');
    assert.equal(vector.anchor.trustLevel, name);
    assert.equal(vector.anchor.status, 'active');
    assert.equal(validateStatement(vector.statement).statementVersion, STATEMENT_VERSION);
    assert.equal(vector.statement.trustLevel, name);
    assert.equal(vector.statement.subjectDigest, subjectDigest(vector.packageFacts));
    assert.equal(vector.statement.subjectDigest, oracleSubjectDigest(vector.packageFacts));
    assert.equal(vector.statement.keyId, vector.anchor.keyId);
    const publicKey = createPublicKey({
      key: Buffer.from(vector.anchor.publicKey, 'base64'), format: 'der', type: 'spki',
    });
    assert.equal(keyIdOf(publicKey), vector.anchor.keyId);
    const signatureBytes = Buffer.from(vector.signature.value, 'base64');
    assert.equal(signatureBytes.length, 64);
    assert.equal(vector.signature.algorithm, SIGNATURE_ALGORITHM);
    const payload = statementPayload(vector.statement);
    assert.deepEqual(payload, oracleStatementPayload(vector.statement));
    assert.equal(cryptoVerify(null, payload, publicKey, signatureBytes), true);
    const tampered = { ...vector.statement, releaseEvidenceRef: 'evidence:release/2026-12-22' };
    assert.equal(cryptoVerify(null, statementPayload(tampered), publicKey, signatureBytes), false);
    if (name === 'platform-first-party') {
      assert.equal(vector.ownerApproval, null);
      assert.equal(vector.statement.ownerApprovalRef, null);
    } else {
      assert.equal(vector.ownerApproval.subjectDigest, vector.statement.subjectDigest);
      assert.equal(vector.statement.ownerApprovalRef, vector.ownerApproval.approvalRef);
      assert.equal(vector.ownerApproval.packageId, vector.statement.packageId);
      assert.equal(vector.ownerApproval.moduleVersion, vector.statement.moduleVersion);
    }
  }
});
