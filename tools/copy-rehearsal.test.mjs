import assert from 'node:assert/strict';
import { createHash, randomUUID } from 'node:crypto';
import { mkdtempSync, mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import test from 'node:test';
import { SERIALIZATION } from './audit-integrity.mjs';
import { archiveName } from './backup-run.mjs';
import {
  COPY_DATABASE, EXPECTED_MIGRATIONS, classifyCopy, copyHistoryCount, expectedMigrationCount,
  markerFor, markerHasEvidence, migrationResult, parseArguments, rehearsalEnvironment,
  requireRehearsalTarget, validateCopyManifest, validateMainArchive, validateMainHistory,
  validateReceipt,
} from './copy-rehearsal.mjs';

const sha = value => createHash('sha256').update(value).digest('hex');
const mainHistory = ['1|1|V1__tenancy_foundation.sql|true'];

function manifestFor(name, archive, overrides = {}) {
  return {
    version: 3,
    archive: name,
    createdAt: '2026-12-07T08:17:26.633Z',
    source: 'authority_pro',
    sourceKind: 'main',
    sourceState: 'main database at V1; dump is read-only',
    acceptanceEvidence: true,
    cipher: 'aes-256-gcm',
    kdf: { algorithm: 'scrypt', N: 32768, r: 8, p: 1, keyBytes: 32 },
    bytes: archive.length,
    archiveSha256: sha(archive),
    dumpSha256: 'a'.repeat(64),
    catalog: { sha256: 'b'.repeat(64), entries: 18 },
    flyway: { rows: 1, history: mainHistory },
    scope: 'manual local test destination; not off-host; no RPO/RTO acceptance',
    ...overrides,
  };
}

function rehearsalRow(overrides = {}) {
  return {
    datname: COPY_DATABASE,
    db_owner: 'authority_pro_owner',
    marker: markerFor(randomUUID()),
    ...overrides,
  };
}

test('parses only the three bounded commands', () => {
  assert.deepEqual(parseArguments(['restore', '--archive', '/outside/a.dump.apb']),
    { command: 'restore', archive: '/outside/a.dump.apb' });
  assert.deepEqual(parseArguments(['migrate']), { command: 'migrate' });
  assert.deepEqual(parseArguments(['drop']), { command: 'drop' });
  for (const args of [
    [],
    ['create'],
    ['restore'],
    ['restore', '--archive'],
    ['restore', '--archive', '/outside/a', '--archive', '/outside/b'],
    ['restore', '--destination', '/outside'],
    ['migrate', '--archive', '/outside/a'],
    ['drop', '--force'],
    ['restore', '--archive', '/outside/a', '--extra', 'x'],
  ]) {
    assert.throws(() => parseArguments(args));
  }
});

test('builds rehearsal markers only from a random UUID', () => {
  const id = randomUUID();
  assert.equal(markerFor(id), `copy-rehearsal-${id}`);
  assert.match(markerFor(id), /^copy-rehearsal-[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
  for (const value of ['', 'copy-rehearsal-fixed', undefined, null, '00000000-0000-0000-0000-000000000000']) {
    assert.throws(() => markerFor(value), /REHEARSAL_ID_INVALID/);
  }
});

test('accepts only an absolute main-source archive outside the repository', () => {
  const directory = mkdtempSync(join(tmpdir(), 'authority-copy-rehearsal-'));
  try {
    const name = archiveName(new Date('2026-12-07T08:17:26.000Z'), '71952d6d');
    const archivePath = join(directory, name);
    const archive = Buffer.from('sealed-archive');
    writeFileSync(archivePath, archive);
    writeFileSync(`${archivePath}.json`, JSON.stringify(manifestFor(name, archive)));
    const info = validateMainArchive(archivePath);
    assert.equal(info.kind, 'main');
    assert.equal(info.name, name);
    const demoName = archiveName(new Date('2026-12-07T08:17:26.000Z'), '71952d6d', 'demo');
    const demoPath = join(directory, demoName);
    writeFileSync(demoPath, archive);
    writeFileSync(`${demoPath}.json`, JSON.stringify(manifestFor(demoName, archive)));
    assert.throws(() => validateMainArchive(demoPath), /COPY_ARCHIVE_NOT_MAIN/);
    assert.throws(() => validateMainArchive(archivePath, directory), /ARCHIVE_INSIDE_REPOSITORY/);
    assert.throws(() => validateMainArchive(name), /ARCHIVE_NOT_ABSOLUTE/);
    assert.throws(() => validateMainArchive(join(directory, 'missing.dump.apb')), /ARCHIVE_MISSING/);
  } finally {
    rmSync(directory, { recursive: true, force: true });
  }
});

test('accepts only a V1 main manifest without an audit block', () => {
  const name = archiveName(new Date('2026-12-07T08:17:26.000Z'), '71952d6d');
  const archive = Buffer.from('sealed-archive');
  assert.equal(validateCopyManifest(manifestFor(name, archive), name, archive).sourceKind, 'main');
  assert.throws(() => validateCopyManifest(manifestFor(name, archive, {
    flyway: { rows: 2, history: [...mainHistory, '2|2|V2__audit_foundation.sql|true'] },
  }), name, archive), /COPY_MANIFEST_NOT_V1/);
  assert.throws(() => validateCopyManifest(manifestFor(name, archive, {
    flyway: { rows: 1, history: ['1|2|V1__tenancy_foundation.sql|true'] },
  }), name, archive), /unexpected version/);
  assert.throws(() => validateCopyManifest(manifestFor(name, archive, {
    flyway: { rows: 1, history: ['1|1|V1__tenancy_foundation.sql|false'] },
  }), name, archive), /not recorded successful/);
  assert.throws(() => validateCopyManifest(manifestFor(name, archive, {
    audit: {
      algorithm: 'sha256', serialization: SERIALIZATION, digest: 'c'.repeat(64), rowCount: 0,
      windowStart: '1970-01-01T00:00:00.000Z', windowEnd: '2026-12-07T08:17:26.633Z',
    },
  }), name, archive), /COPY_MANIFEST_AUDIT_PRESENT/);
  assert.throws(() => validateCopyManifest(
    manifestFor(name, archive, { archiveSha256: 'f'.repeat(64) }), name, archive),
  /MANIFEST_ARCHIVE_SHA256/);
});

test('classifies the fixed copy database state and refuses reuse without passed evidence', () => {
  assert.equal(classifyCopy([]), 'absent');
  const row = rehearsalRow();
  assert.equal(classifyCopy([row]), 'rehearsal');
  assert.equal(requireRehearsalTarget([row], true), row.marker);
  assert.throws(() => requireRehearsalTarget([row], false), /COPY_REUSE_UNAUTHORIZED/);
  assert.throws(() => requireRehearsalTarget([], true), /COPY_TARGET_MISSING/);
  assert.throws(() => classifyCopy([{ ...row, db_owner: 'authority_pro_operator' }]), /COPY_STATE_INVALID/);
  assert.throws(() => classifyCopy([{ ...row, marker: '' }]), /COPY_STATE_INVALID/);
  assert.throws(() => classifyCopy([{ ...row, marker: 'l07-ui-' + randomUUID() }]), /COPY_STATE_INVALID/);
  assert.throws(() => classifyCopy([{ ...row, datname: 'authority_pro' }]), /COPY_STATE_INVALID/);
  assert.throws(() => classifyCopy([row, row]), /COPY_STATE_INVALID/);
});

test('requires a passed restore evidence record carrying the copy marker', () => {
  const directory = mkdtempSync(join(tmpdir(), 'authority-copy-evidence-'));
  try {
    const marker = markerFor(randomUUID());
    assert.equal(markerHasEvidence(marker, directory), false);
    writeFileSync(join(directory, 'failed.json'), JSON.stringify({ command: 'restore', marker, result: 'failed' }));
    writeFileSync(join(directory, 'other.json'), JSON.stringify({
      command: 'restore', marker: markerFor(randomUUID()), result: 'passed',
    }));
    writeFileSync(join(directory, 'migrate.json'), JSON.stringify({ command: 'migrate', marker, result: 'passed' }));
    writeFileSync(join(directory, 'broken.json'), '{not json');
    assert.equal(markerHasEvidence(marker, directory), false);
    writeFileSync(join(directory, 'passed.json'), JSON.stringify({ command: 'restore', marker, result: 'passed' }));
    assert.equal(markerHasEvidence(marker, directory), true);
    assert.equal(markerHasEvidence('not-a-marker', directory), false);
  } finally {
    rmSync(directory, { recursive: true, force: true });
  }
});

test('computes the remaining migrations from the copy Flyway history', () => {
  assert.equal(EXPECTED_MIGRATIONS, 14);
  assert.equal(expectedMigrationCount(1), 13);
  assert.equal(expectedMigrationCount(5), 9);
  assert.equal(expectedMigrationCount(14), 0);
  for (const value of [0, 15, -1, 1.5, '1', null]) {
    assert.throws(() => expectedMigrationCount(value), /COPY_HISTORY_INVALID/);
  }
  assert.equal(copyHistoryCount(mainHistory), 1);
  const fourteen = [
    ...mainHistory,
    '2|2|V2__audit_foundation.sql|true',
    '3|3|V3__identity_access_foundation.sql|true',
    '4|4|V4__session_store_and_provisioning.sql|true',
    '5|5|V5__platform_inventory_permission.sql|true',
    '6|6|V6__login_throttle_store.sql|true',
    '7|7|V7__identity_account_lifecycle.sql|true',
    '8|8|V8__identity_password_reset.sql|true',
    '9|9|V9__audit_retention_tenant_enumeration.sql|true',
    '10|10|V10__audit_orphan_tenant_enumeration.sql|true',
    '11|11|V11__runtime_durable_publication.sql|true',
    '12|12|V12__runtime_command_idempotency.sql|true',
    '13|13|V13__runtime_workflow.sql|true',
    '14|14|V14__identity_oidc_federation.sql|true',
  ];
  assert.equal(copyHistoryCount(fourteen), 14);
  assert.throws(() => copyHistoryCount([]), /COPY_HISTORY_INVALID/);
  assert.throws(() => copyHistoryCount([...fourteen, '15|15|V15__extra.sql|true']), /COPY_HISTORY_INVALID/);
  assert.throws(() => copyHistoryCount(['1|2|V2__audit_foundation.sql|true']), /COPY_HISTORY_INVALID/);
  assert.throws(() => copyHistoryCount(['1|1|V1__tenancy_foundation.sql|false']), /COPY_HISTORY_INVALID/);
});

test('requires the main database to remain at V1 success', () => {
  assert.equal(validateMainHistory(mainHistory), mainHistory[0]);
  assert.throws(() => validateMainHistory([]), /MAIN_NOT_V1/);
  assert.throws(() => validateMainHistory([...mainHistory, '2|2|V2__audit_foundation.sql|true']), /MAIN_NOT_V1/);
  assert.throws(() => validateMainHistory(['1|2|V2__audit_foundation.sql|true']), /MAIN_NOT_V1/);
  assert.throws(() => validateMainHistory(['1|1|V1__tenancy_foundation.sql|false']), /MAIN_NOT_V1/);
});

test('requires the packaged receipt to match the JAR digest', () => {
  const digest = 'd'.repeat(64);
  assert.equal(validateReceipt(`${digest}\n`, digest), digest);
  assert.throws(() => validateReceipt(`${'e'.repeat(64)}\n`, digest), /COPY_ARTIFACT_DRIFT/);
  assert.throws(() => validateReceipt('', digest), /COPY_ARTIFACT_DRIFT/);
  assert.throws(() => validateReceipt(digest, 'not-a-digest'), /COPY_ARTIFACT_INVALID/);
});

test('builds a sanitized migrate-local environment for the copy only', () => {
  const environment = rehearsalEnvironment({
    Path: '/usr/bin', AUTHORITY_PRO_MODE: 'data-local', AUTHORITY_PRO_DATABASE: 'authority_pro',
    AUTHORITY_PRO_PASSWORD: 'private-input', PGPASSWORD: 'private-input', SPRING_APPLICATION_JSON: '{}',
    JAVA_HOME: '/jdk', JAVA_TOOL_OPTIONS: '-Dx', SYSTEMROOT: 'C:\\Windows',
  });
  assert.equal(environment.AUTHORITY_PRO_MODE, 'migrate-local');
  assert.equal(environment.AUTHORITY_PRO_DATABASE, COPY_DATABASE);
  assert.equal(environment.Path, '/usr/bin');
  assert.equal(environment.SYSTEMROOT, 'C:\\Windows');
  for (const key of Object.keys(environment)) {
    assert.ok(!/^(AUTHORITY_PRO_(?!MODE$|DATABASE$)|SPRING_|SERVER_|MANAGEMENT_|PG|FLYWAY_|JDBC_|HIKARI_|DATABASE_|DB_|COMPOSE_|JAVA_)/i
      .test(key), key);
  }
});

test('parses only a successful packaged MIGRATION_OK token', () => {
  assert.equal(migrationResult(0, 'MIGRATION_OK count=9\n'), 9);
  assert.equal(migrationResult(0, 'noise\nMIGRATION_OK count=0\r\n'), 0);
  assert.throws(() => migrationResult(2, 'MIGRATION_OK count=9\n'), /COPY_MIGRATE_FAILED/);
  assert.throws(() => migrationResult(null, ''), /COPY_MIGRATE_FAILED/);
  assert.throws(() => migrationResult(0, 'MIGRATION_OK count=many\n'), /COPY_MIGRATE_UNEXPECTED/);
  assert.throws(() => migrationResult(0, 'MIGRATION_FAILED\n'), /COPY_MIGRATE_UNEXPECTED/);
  assert.throws(() => migrationResult(0, ''), /COPY_MIGRATE_UNEXPECTED/);
});
