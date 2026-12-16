import assert from 'node:assert/strict';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import test from 'node:test';
import {
  COPY_DATABASE, COPY_MARKER_PATTERN, assertEligibleDatabase, copyAuthorization, currentRehearsalMarker,
  rehearsalEvidence, verifyLiveCopyMarker,
} from './copy-target.mjs';
import { parseArguments as parseL04 } from './l04-audit.mjs';
import { parseArguments as parseL05 } from './l05-identity.mjs';
import { parseArguments as parseL06 } from './l06-inventory.mjs';
import {
  classifyCluster, classifyTarget, parseArguments as parseL07, validateDatabaseName,
} from './l07-ui.mjs';
import {
  connectionOptions, parseArguments as parseL08, selectL05PoolEvidence, validatePhaseA,
} from './l08-http.mjs';
import { parseArguments as parseLifecycle } from './identity-lifecycle.mjs';
import { parseArguments as parseReset } from './password-reset.mjs';
import { parseArguments as parseSessions } from './operator-sessions.mjs';
import { parseArguments as parseRetention } from './audit-retention.mjs';
import { SERIALIZATION, parseAnchorEvidence, parseArguments as parseIntegrity } from './audit-integrity.mjs';

const marker = 'copy-rehearsal-7b1ab481-e978-4076-9366-fd734f8255cd';
const restore = { version: 1, id: 'restore-1', at: '2026-12-16T10:00:00.000Z', command: 'restore',
  target: COPY_DATABASE, marker, result: 'passed' };
const migrate = { version: 1, id: 'migrate-1', at: '2026-12-16T10:05:00.000Z', command: 'migrate',
  target: COPY_DATABASE, marker, result: 'passed' };
const start = '2026-12-01T00:00:00.000Z';
const end = '2026-12-02T00:00:00.000Z';

function evidenceDirectory(t, records) {
  const directory = mkdtempSync(join(tmpdir(), 'authority-copy-target-'));
  t.after(() => rmSync(directory, { recursive: true, force: true }));
  records.forEach((record, index) => writeFileSync(join(directory, `${index}.json`),
    typeof record === 'string' ? record : `${JSON.stringify(record)}\n`));
  return directory;
}

test('copy marker pattern accepts only the fixed rehearsal marker shape', () => {
  assert.ok(COPY_MARKER_PATTERN.test(marker));
  for (const value of ['l07-ui-6f1d6d47-6a4a-4f4d-9c8e-6c3f8f2b1a01', `copy-rehearsal-${'0'.repeat(8)}-0000-0000-0000-000000000000`,
    `${marker} `, marker.toUpperCase(), '']) {
    assert.ok(!COPY_MARKER_PATTERN.test(value), value);
  }
});

test('the copy is authorized only by a passed restore and a passed migrate on the same marker', (t) => {
  const complete = evidenceDirectory(t, [restore, migrate]);
  assert.equal(copyAuthorization(COPY_DATABASE, complete), marker);
  assert.deepEqual(rehearsalEvidence(marker, complete), { marker, restore: 'restore-1', migrate: 'migrate-1' });
  const restoreOnly = evidenceDirectory(t, [restore]);
  assert.throws(() => copyAuthorization(COPY_DATABASE, restoreOnly), /COPY_REHEARSAL_EVIDENCE_MISSING/);
  const migrateOnly = evidenceDirectory(t, [migrate]);
  assert.throws(() => copyAuthorization(COPY_DATABASE, migrateOnly), /COPY_REHEARSAL_EVIDENCE_MISSING/);
  const failed = evidenceDirectory(t, [restore, { ...migrate, result: 'failed' }]);
  assert.throws(() => copyAuthorization(COPY_DATABASE, failed), /COPY_REHEARSAL_EVIDENCE_MISSING/);
  const foreign = evidenceDirectory(t, [restore, { ...migrate, target: 'authority_pro' }]);
  assert.throws(() => copyAuthorization(COPY_DATABASE, foreign), /COPY_REHEARSAL_EVIDENCE_MISSING/);
  const malformed = evidenceDirectory(t, [restore, migrate, '{broken', '[]']);
  assert.equal(copyAuthorization(COPY_DATABASE, malformed), marker);
  const missing = evidenceDirectory(t, []);
  assert.throws(() => copyAuthorization(COPY_DATABASE, missing), /COPY_REHEARSAL_EVIDENCE_MISSING/);
  assert.equal(copyAuthorization('authority_pro', complete), null);
});

test('the current rehearsal marker ignores newer migrate evidence that lacks its restore proof', (t) => {
  const newer = 'copy-rehearsal-11111111-2222-4333-8444-555555555555';
  const directory = evidenceDirectory(t, [restore, migrate,
    { ...migrate, id: 'migrate-2', at: '2026-12-16T11:00:00.000Z', marker: newer }]);
  assert.equal(currentRehearsalMarker(directory), marker);
});

test('eligible database assertion accepts the fixed base list or the authorized copy only', (t) => {
  const complete = evidenceDirectory(t, [restore, migrate]);
  assert.equal(assertEligibleDatabase('authority_pro_l04_audit_test', ['authority_pro_l04_audit_test'], 'X_REFUSED', complete),
    'authority_pro_l04_audit_test');
  assert.equal(assertEligibleDatabase(COPY_DATABASE, ['authority_pro_l04_audit_test'], 'X_REFUSED', complete), COPY_DATABASE);
  for (const database of ['authority_pro', 'postgres', 'authority_pro_copy_rehearsal2', 'authority_pro_copy', '', undefined]) {
    assert.throws(() => assertEligibleDatabase(database, ['authority_pro_l04_audit_test'], 'X_REFUSED', complete),
      /X_REFUSED/);
  }
  const empty = evidenceDirectory(t, []);
  assert.throws(() => assertEligibleDatabase(COPY_DATABASE, ['authority_pro_l04_audit_test'], 'X_REFUSED', empty),
    /COPY_REHEARSAL_EVIDENCE_MISSING/);
});

test('the live marker check never spawns docker for other databases and refuses an empty store', (t) => {
  const complete = evidenceDirectory(t, [restore, migrate]);
  assert.equal(verifyLiveCopyMarker('authority_pro', 'short', 'X_REFUSED', complete), null);
  assert.throws(() => verifyLiveCopyMarker(COPY_DATABASE, 'short', 'X_REFUSED', complete),
    /X_REFUSED the operator password is missing/);
  const empty = evidenceDirectory(t, []);
  assert.throws(() => verifyLiveCopyMarker(COPY_DATABASE, 'a'.repeat(40), 'X_REFUSED', empty),
    /COPY_REHEARSAL_EVIDENCE_MISSING/);
});

test('L04, L05 and L06 qualification tools accept the copy only with rehearsal evidence', (t) => {
  const complete = evidenceDirectory(t, [restore, migrate]);
  const empty = evidenceDirectory(t, []);
  for (const [parse, token] of [[parseL04, 'L04_AUDIT_REFUSED'], [parseL05, 'L05_IDENTITY_REFUSED'],
    [parseL06, 'L06_INVENTORY_REFUSED']]) {
    assert.deepEqual(parse(['qualify'], complete), { copy: false });
    assert.deepEqual(parse(['qualify', '--copy-rehearsal'], complete), { copy: true });
    assert.throws(() => parse(['qualify', '--copy-rehearsal'], empty), /COPY_REHEARSAL_EVIDENCE_MISSING/);
    for (const args of [['qualify', '--database', 'authority_pro'], ['qualify', '--copy-rehearsal', 'x'],
      ['qualify', '--main'], ['run'], []]) {
      assert.throws(() => parse(args, complete), new RegExp(token));
    }
  }
});

test('L07 accepts the copy only with rehearsal evidence and keeps other targets refused', (t) => {
  const complete = evidenceDirectory(t, [restore, migrate]);
  const empty = evidenceDirectory(t, []);
  assert.deepEqual(parseL07(['prepare'], complete), { command: 'prepare', copy: false });
  assert.deepEqual(parseL07(['run', '--copy-rehearsal'], complete), { command: 'run', copy: true });
  assert.deepEqual(parseL07(['verify', '--copy-rehearsal'], complete), { command: 'verify', copy: true });
  assert.throws(() => parseL07(['run', '--copy-rehearsal'], empty), /COPY_REHEARSAL_EVIDENCE_MISSING/);
  for (const args of [['run', '--database', COPY_DATABASE], ['drop'], ['prepare', '--copy'], ['run', '--copy-rehearsal', 'x']]) {
    assert.throws(() => parseL07(args, complete), /COMMAND_INVALID/);
  }
  assert.equal(validateDatabaseName('authority_pro_l07_ui_test', false, complete), 'authority_pro_l07_ui_test');
  assert.equal(validateDatabaseName(COPY_DATABASE, true, complete), COPY_DATABASE);
  for (const database of ['authority_pro', 'postgres', COPY_DATABASE, '']) {
    assert.throws(() => validateDatabaseName(database, false, complete), /DATABASE_SELECTION_INVALID/);
  }
  assert.throws(() => validateDatabaseName(COPY_DATABASE, true, empty), /COPY_REHEARSAL_EVIDENCE_MISSING/);
});

test('L07 target and cluster classification handle the fixed copy without admitting strangers', () => {
  assert.equal(classifyTarget([], false), 'absent');
  assert.equal(classifyTarget([], false, true), 'missing');
  assert.equal(classifyTarget([{ db_owner: 'authority_pro_owner', marker }], true, true), 'reusable');
  assert.throws(() => classifyTarget([{ db_owner: 'authority_pro_owner', marker }], true, false), /DATABASE_MARKER_INVALID/);
  assert.throws(() => classifyTarget([{ db_owner: 'authority_pro_owner', marker: 'l07-ui-6f1d6d47-6a4a-4f4d-9c8e-6c3f8f2b1a01' }], true, true),
    /DATABASE_MARKER_INVALID/);
  assert.throws(() => classifyTarget([{ db_owner: 'authority_pro_owner', marker }], false, true), /DATABASE_REUSE_UNAUTHORIZED/);
  assert.throws(() => classifyTarget([{ db_owner: 'authority_pro_operator', marker }], true, true), /DATABASE_MARKER_INVALID/);
  assert.throws(() => classifyCluster(['postgres', 'authority_pro', COPY_DATABASE]), /DATABASE_COLLISION/);
  assert.equal(classifyCluster(['postgres', 'authority_pro', COPY_DATABASE], true), 'clean');
  assert.throws(() => classifyCluster(['postgres', 'authority_pro', COPY_DATABASE, 'authority_pro_rogue'], true), /DATABASE_COLLISION/);
});

test('L08 CLI and connections accept the copy only with rehearsal evidence', (t) => {
  const complete = evidenceDirectory(t, [restore, migrate]);
  const empty = evidenceDirectory(t, []);
  const phaseA = 'run-20261216T120000Z';
  const args = ['run', '--database', COPY_DATABASE, '--phase-a', phaseA, '--confirm-disposable'];
  assert.deepEqual(parseL08(args, complete), { command: 'run', database: COPY_DATABASE, phaseA });
  assert.throws(() => parseL08(args, empty), /COPY_REHEARSAL_EVIDENCE_MISSING/);
  assert.throws(() => parseL08(args.slice(0, -1), complete), /EXPLICIT_CONFIRMATION_REQUIRED/);
  for (const database of ['authority_pro', 'postgres', 'authority_pro_copy', 'authority_pro_copy_rehearsal2', '']) {
    assert.throws(() => parseL08(['run', '--database', database, '--phase-a', phaseA, '--confirm-disposable'], complete),
      /DATABASE_SELECTION_INVALID/);
    assert.throws(() => connectionOptions(database, 'authority_pro_operator', 'not-used', complete), /DATABASE_SELECTION_INVALID/);
  }
  assert.throws(() => connectionOptions(COPY_DATABASE, 'authority_pro_operator', 'not-used', empty), /COPY_REHEARSAL_EVIDENCE_MISSING/);
  const options = connectionOptions(COPY_DATABASE, 'authority_pro_operator', 'not-used', complete);
  assert.equal(options.database, COPY_DATABASE);
  assert.throws(() => connectionOptions(COPY_DATABASE, 'postgres', 'not-used', complete), /DATABASE_ROLE_INVALID/);
});

test('L08 phase A evidence must target the copy with the copy marker when the copy is selected', (t) => {
  const complete = evidenceDirectory(t, [restore, migrate]);
  const empty = evidenceDirectory(t, []);
  const header = { version: 1, kind: 'l08-increment1-inputs',
    target: { database: COPY_DATABASE, container: 'authority-pro-postgres', containerId: 'a'.repeat(64) },
    artifacts: { backendJar: { sha256: 'b'.repeat(64) } } };
  const items = { items: { 14: { status: 'PASS', values: { database: COPY_DATABASE, appliedMigrations: 10,
    newMigrations: 0, marker } } } };
  assert.equal(validatePhaseA(header, items, complete), marker);
  assert.throws(() => validatePhaseA(header, items, empty), /COPY_REHEARSAL_EVIDENCE_MISSING/);
  const l07Marker = 'l07-ui-6f1d6d47-6a4a-4f4d-9c8e-6c3f8f2b1a01';
  assert.throws(() => validatePhaseA(header, { items: { 14: { ...items.items[14],
    values: { ...items.items[14].values, marker: l07Marker } } } }, complete), /PHASE_A_MIGRATIONS_INVALID/);
  assert.throws(() => validatePhaseA(header, { items: { 14: { ...items.items[14],
    values: { ...items.items[14].values, database: 'authority_pro_l07_ui_test' } } } }, complete), /PHASE_A_MIGRATIONS_INVALID/);
  assert.throws(() => validatePhaseA({ ...header, target: { ...header.target, database: 'authority_pro' } }, items, complete),
    /DATABASE_SELECTION_INVALID/);
});

test('L08 pooled L05 evidence selection is scoped to the selected database', () => {
  const checks = ['pool_reuse_has_no_tenant_context', 'rollback_clears_tenant_context'];
  const l07Run = { value: { database: 'authority_pro_l05_identity_test', checks, mainDatabaseUnchanged: true,
    createdAt: '2026-12-16T10:00:00.000Z', runId: 'r1' } };
  const copyRun = { value: { database: COPY_DATABASE, checks, mainDatabaseUnchanged: true,
    createdAt: '2026-12-16T11:00:00.000Z', runId: 'r2' } };
  assert.equal(selectL05PoolEvidence([l07Run, copyRun]).value.runId, 'r1');
  assert.equal(selectL05PoolEvidence([l07Run, copyRun], COPY_DATABASE).value.runId, 'r2');
  assert.equal(selectL05PoolEvidence([l07Run], COPY_DATABASE), null);
});

test('packaged identity tools and audit tools accept the copy only with rehearsal evidence', (t) => {
  const complete = evidenceDirectory(t, [restore, migrate]);
  const empty = evidenceDirectory(t, []);
  const parseLifecycleCopy = parseLifecycle(['--database', COPY_DATABASE, '--account', 'operator.target',
    '--action', 'disable', '--execute'], complete);
  assert.equal(parseLifecycleCopy.database, COPY_DATABASE);
  assert.throws(() => parseLifecycle(['--database', COPY_DATABASE, '--account', 'operator.target',
    '--action', 'disable', '--execute'], empty), /COPY_REHEARSAL_EVIDENCE_MISSING/);
  assert.throws(() => parseLifecycle(['--database', 'authority_pro', '--account', 'operator.target',
    '--action', 'disable', '--execute'], complete), /IDENTITY_LIFECYCLE_REFUSED/);
  assert.equal(parseReset(['--database', COPY_DATABASE, '--account', 'operator.target', '--execute'], complete).database,
    COPY_DATABASE);
  assert.throws(() => parseReset(['--database', COPY_DATABASE, '--account', 'operator.target', '--execute'], empty),
    /COPY_REHEARSAL_EVIDENCE_MISSING/);
  assert.throws(() => parseReset(['--database', 'authority_pro', '--account', 'operator.target', '--execute'], complete),
    /PASSWORD_RESET_REFUSED/);
  assert.equal(parseSessions(['--database', COPY_DATABASE, '--account', 'operator.target', '--execute'], complete).database,
    COPY_DATABASE);
  assert.throws(() => parseSessions(['--database', COPY_DATABASE, '--account', 'operator.target', '--execute'], empty),
    /COPY_REHEARSAL_EVIDENCE_MISSING/);
  assert.throws(() => parseSessions(['--database', 'authority_pro', '--account', 'operator.target', '--execute'], complete),
    /SESSIONS_REVOKE_REFUSED/);
  assert.deepEqual(parseRetention(['--database', COPY_DATABASE], complete), { execute: false, database: COPY_DATABASE });
  assert.throws(() => parseRetention(['--database', COPY_DATABASE], empty), /COPY_REHEARSAL_EVIDENCE_MISSING/);
  assert.throws(() => parseRetention(['--database', 'authority_pro'], complete), /AUDIT_RETENTION_REFUSED/);
  const window = ['--window-start', start, '--window-end', end];
  assert.equal(parseIntegrity(['anchor', '--database', COPY_DATABASE, ...window], new Date(end), complete).database,
    COPY_DATABASE);
  assert.throws(() => parseIntegrity(['anchor', '--database', COPY_DATABASE, ...window], new Date(end), empty),
    /COPY_REHEARSAL_EVIDENCE_MISSING/);
  assert.throws(() => parseIntegrity(['anchor', '--database', 'authority_pro', ...window], new Date(end), complete),
    /AUDIT_INTEGRITY_REFUSED/);
  const anchor = { version: 2, serialization: SERIALIZATION, command: 'anchor', database: COPY_DATABASE,
    digest: 'a'.repeat(64), rowCount: 3, windowStart: start, windowEnd: end };
  assert.equal(parseAnchorEvidence(JSON.stringify(anchor), complete).database, COPY_DATABASE);
  assert.throws(() => parseAnchorEvidence(JSON.stringify(anchor), empty), /AUDIT_INTEGRITY_REFUSED/);
});
