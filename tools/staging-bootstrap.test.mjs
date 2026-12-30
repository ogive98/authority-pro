import assert from 'node:assert/strict';
import { test } from 'node:test';
import {
  EXPECTED_MIGRATIONS,
  STAGING_DATABASE,
  assertAllowedDatabase,
  classifyTarget,
  migrationResult,
  parseArguments,
  parseHistory,
  parseTargetRows,
  stagingEnvironment,
  validateHistory,
  validateReceipt,
  verificationResult,
} from './staging-bootstrap.mjs';

test('accepts only prepare and verify commands', () => {
  assert.equal(parseArguments(['prepare']), 'prepare');
  assert.equal(parseArguments(['verify']), 'verify');
  for (const args of [[], ['drop'], ['prepare', '--force'], ['bootstrap'], 'prepare']) {
    assert.throws(() => parseArguments(args), /prepare \| verify/);
  }
});

test('allows only the local catalog and fixed staging database targets', () => {
  assert.equal(assertAllowedDatabase('postgres'), 'postgres');
  assert.equal(assertAllowedDatabase(STAGING_DATABASE), STAGING_DATABASE);
  for (const database of ['authority_pro', 'template1', 'authority_pro_staging2', '', null, undefined]) {
    assert.throws(() => assertAllowedDatabase(database), /STAGING_DATABASE_INVALID/);
  }
});

test('classifies only an absent target or an owned marked staging database as usable', () => {
  assert.equal(classifyTarget([]), 'absent');
  const row = {
    datname: STAGING_DATABASE,
    db_owner: 'authority_pro_owner',
    marker: 'authority-pro-staging-local',
    allowconn: 'true',
    connlimit: '8',
  };
  assert.equal(classifyTarget([row]), 'present');
  for (const changed of [
    { ...row, datname: 'authority_pro' },
    { ...row, db_owner: 'authority_pro_operator' },
    { ...row, marker: '' },
    { ...row, marker: 'l07-ui' },
  ]) {
    assert.throws(() => classifyTarget([changed]), /STAGING_DATABASE_INVALID/);
  }
  assert.throws(() => classifyTarget([row, row]), /STAGING_DATABASE_INVALID/);
  assert.equal(parseTargetRows(`${STAGING_DATABASE}|authority_pro_owner|authority-pro-staging-local|true|8\n`)
    .at(0).db_owner, 'authority_pro_owner');
});

test('requires a complete V1 to V14 successful SQL history with checksums', () => {
  const rows = Array.from({ length: EXPECTED_MIGRATIONS }, (_, index) => ({
    version: String(index + 1),
    success: 'true',
    type: 'SQL',
    checksum: 'true',
  }));
  assert.equal(validateHistory(rows), EXPECTED_MIGRATIONS);
  assert.equal(parseHistory(rows.map(row =>
    `${row.version}|${row.success}|${row.type}|${row.checksum}`).join('\n')).length, EXPECTED_MIGRATIONS);
  for (const invalid of [
    rows.slice(0, -1),
    rows.map((row, index) => index === 2 ? { ...row, success: 'false' } : row),
    rows.map((row, index) => index === 2 ? { ...row, version: '99' } : row),
    rows.map((row, index) => index === 2 ? { ...row, checksum: 'false' } : row),
  ]) {
    assert.throws(() => validateHistory(invalid), /STAGING_HISTORY_INVALID/);
  }
});

test('accepts only exact packaged migration and verification outcomes', () => {
  assert.equal(migrationResult(0, 'MIGRATION_OK count=14\r\n'), 14);
  assert.throws(() => migrationResult(2, 'MIGRATION_OK count=14\n'), /STAGING_MIGRATE_FAILED/);
  assert.throws(() => migrationResult(0, 'MIGRATION_OK count=many\n'), /STAGING_MIGRATE_UNEXPECTED/);
  assert.equal(verificationResult(0, 'STAGING_DATABASE_OK\n'), 'STAGING_DATABASE_OK');
  assert.throws(() => verificationResult(2, 'STAGING_DATABASE_OK\n'), /STAGING_VERIFY_FAILED/);
  assert.throws(() => verificationResult(0, 'STAGING_DATABASE_OK\nSTAGING_DATABASE_OK\n'), /STAGING_VERIFY_UNEXPECTED/);
});

test('requires the packaged receipt to match the JAR digest', () => {
  const digest = 'a'.repeat(64);
  assert.equal(validateReceipt(`${digest}\n`, digest), digest);
  assert.throws(() => validateReceipt(`${'b'.repeat(64)}\n`, digest), /STAGING_ARTIFACT_DRIFT/);
  assert.throws(() => validateReceipt('', 'invalid'), /STAGING_ARTIFACT_INVALID/);
});

test('builds a sanitized packaged environment with fixed loopback coordinates only', () => {
  for (const mode of ['migrate-staging-local', 'verify-staging-local']) {
    const environment = stagingEnvironment({
      PATH: 'private-input',
      PGPASSWORD: 'private-input',
      AUTHORITY_PRO_DATABASE: 'authority_pro',
      AUTHORITY_PRO_RUNTIME_PASSWORD_FILE: '/private-input',
      SPRING_APPLICATION_JSON: 'private-input',
    }, mode);
    assert.equal(environment.AUTHORITY_PRO_MODE, mode);
    assert.equal(environment.AUTHORITY_PRO_DB_HOST, '127.0.0.1');
    assert.equal(environment.AUTHORITY_PRO_DB_PORT, '5434');
    assert.equal(environment.PATH, 'private-input');
    for (const key of Object.keys(environment)) {
      assert.ok(!/^(AUTHORITY_PRO_(?!MODE$|DB_HOST$|DB_PORT$)|PG|SPRING_)/i.test(key), key);
    }
  }
  assert.throws(() => stagingEnvironment({}, 'staging'), /STAGING_MODE_INVALID/);
});
