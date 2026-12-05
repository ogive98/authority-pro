import assert from 'node:assert/strict';
import test from 'node:test';
import {
  ELIGIBLE_DATABASES, RETENTION_DAYS, countStatement, cutoffExpression, enumerationStatement,
  globalCountStatement, orphanCountStatement, parseArguments, parseDeletedCounts, requireActivation,
  retentionTransaction,
} from './audit-retention.mjs';

const RUN_ID = '11111111-2222-3333-4444-555555555555';
const TENANT = 'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee';
const WINDOW_START = '2026-09-01T00:00:00.000Z';
const WINDOW_END = '2026-11-30T00:00:00.000Z';

test('the owner decision fixes retention at 90 days on qualification databases only', () => {
  assert.equal(RETENTION_DAYS, 90);
  assert.ok(ELIGIBLE_DATABASES.every(name => name.startsWith('authority_pro_l') && name.endsWith('_test')));
  assert.ok(!ELIGIBLE_DATABASES.includes('authority_pro'));
});

test('arguments require one eligible database and refuse everything else', () => {
  assert.deepEqual(parseArguments(['--database', 'authority_pro_l07_ui_test']), { execute: false, database: 'authority_pro_l07_ui_test' });
  assert.deepEqual(parseArguments(['--database', 'authority_pro_l04_audit_test', '--execute']),
    { execute: true, database: 'authority_pro_l04_audit_test' });
  for (const args of [[], ['--database'], ['--database', 'authority_pro'], ['--database', 'postgres'],
    ['--database', 'authority_pro_l07_ui_test', '--force'],
    ['--database', 'authority_pro_l07_ui_test', '--database', 'authority_pro_l04_audit_test']]) {
    assert.throws(() => parseArguments(args), /AUDIT_RETENTION_REFUSED|Choose --database|requires a value|Unexpected retention argument|given once/);
  }
});

test('execution stays disabled until the owner activates it explicitly', () => {
  assert.equal(requireActivation(false, {}), false);
  assert.throws(() => requireActivation(true, {}), /AUDIT_RETENTION_DISABLED/);
  assert.throws(() => requireActivation(true, { AUTHORITY_PRO_AUDIT_RETENTION: 'yes' }), /AUDIT_RETENTION_DISABLED/);
  assert.equal(requireActivation(true, { AUTHORITY_PRO_AUDIT_RETENTION: 'execute' }), true);
});

test('tenant enumeration unions identifiers only and reveals no audit content', () => {
  const statement = enumerationStatement();
  assert.equal(statement, 'SELECT tenant_id FROM tenancy.tenants UNION '
    + 'SELECT tenant_id FROM audit.tenant_records ORDER BY tenant_id;');
  assert.ok(!statement.includes('name'));
  assert.ok(!statement.includes('*'));
  assert.ok(!statement.includes('action_code'));
  assert.equal(orphanCountStatement(),
    'SELECT count(*) FROM (SELECT tenant_id FROM audit.tenant_records '
    + 'EXCEPT SELECT tenant_id FROM tenancy.tenants) orphan;');
});

test('the cutoff is a fixed SQL interval, not a caller-supplied value', () => {
  assert.equal(cutoffExpression(), "now() - interval '90 days'");
  assert.equal(cutoffExpression(1), "now() - interval '1 days'");
  for (const days of [0, -1, 1.5, 4000, '90']) assert.throws(() => cutoffExpression(days), /Retention window/);
});

test('counts only touch allowlisted audit tables and the owner role reads globally', () => {
  assert.match(countStatement('tenant_records'), /FROM audit\.tenant_records/);
  assert.match(countStatement('security_attempts'), /FROM audit\.security_attempts/);
  assert.throws(() => countStatement('tenants'), /Only audit tables/);
  assert.throws(() => countStatement('users'), /Only audit tables/);
  for (const table of ['control_plane_records', 'security_attempts']) {
    const statement = globalCountStatement(table);
    assert.ok(statement.includes('SET LOCAL ROLE authority_pro_owner'));
    assert.ok(statement.includes(`count(*) FROM audit.${table}`));
    assert.ok(!statement.includes('tenant_id'));
    assert.ok(!statement.includes('DELETE'));
  }
  assert.throws(() => globalCountStatement('tenant_records'), /Only unscoped audit tables/);
});

test('one transaction scopes every tenant purge and never commits early', () => {
  const statement = retentionTransaction(RUN_ID, WINDOW_START, WINDOW_END, [TENANT]);
  assert.equal([...statement.matchAll(/^BEGIN;$/gm)].length, 1);
  assert.equal([...statement.matchAll(/^COMMIT;$/gm)].length, 1);
  assert.ok(statement.startsWith('BEGIN;'));
  assert.ok(statement.trimEnd().endsWith('COMMIT;'));
  for (const fragment of ['SET LOCAL ROLE authority_pro_owner', `app.tenant_id = '${TENANT}'`,
    'app.user_id', "interval '90 days'", 'RETURNING 1', `tenant_id = '${TENANT}'`,
    'CREATE TEMP TABLE retention_purged', 'ON COMMIT DROP']) {
    assert.ok(statement.includes(fragment), `Missing ${fragment}`);
  }
  assert.throws(() => retentionTransaction(RUN_ID, WINDOW_START, WINDOW_END, ["x' OR 1=1"]), /Tenant scope/);
  assert.throws(() => retentionTransaction(RUN_ID, WINDOW_START, WINDOW_END, [TENANT, TENANT]), /unique/);
});

test('purges and their durable retention proof share one transaction', () => {
  const statement = retentionTransaction(RUN_ID, WINDOW_START, WINDOW_END, [TENANT]);
  const proof = statement.indexOf('INSERT INTO audit.control_plane_records');
  const commit = statement.lastIndexOf('COMMIT;');
  assert.ok(proof > 0 && proof < commit);
  assert.ok(!statement.slice(statement.indexOf('BEGIN;') + 'BEGIN;'.length, proof).includes('COMMIT;'));
  for (const table of ['control_plane_records', 'security_attempts']) {
    const line = statement.split('\n').find(value => value.includes(`DELETE FROM audit.${table}`));
    assert.ok(line.includes('RETURNING 1'));
    assert.ok(!line.includes('tenant_id ='));
  }
  for (const fragment of [`SELECT '${RUN_ID}', 'audit.retention.executed'`, `'${RUN_ID}'`, "'service', 'retention'",
    "'policyRevision', 1", `'windowStart', '${WINDOW_START}'`, `'windowEnd', '${WINDOW_END}'`,
    "'removedCount', (SELECT coalesce(sum(removed), 0) FROM retention_purged)",
    'SELECT table_name, removed FROM retention_purged']) {
    assert.ok(statement.includes(fragment), `Missing ${fragment}`);
  }
});

test('the transaction reports exactly one non-negative count per audit table', () => {
  assert.deepEqual(parseDeletedCounts('SET\ncontrol_plane_records|2\nsecurity_attempts|0\ntenant_records|10\nCOMMIT'), {
    tenant_records: 10, control_plane_records: 2, security_attempts: 0,
  });
  assert.throws(() => parseDeletedCounts('control_plane_records|1\nsecurity_attempts|1'), /purge result missing/);
  assert.throws(() => parseDeletedCounts('tenant_records|1\ntenant_records|2\n'
    + 'control_plane_records|1\nsecurity_attempts|1'), /duplicate purge result/);
  assert.throws(() => parseDeletedCounts('tenant_records|999999999999999999999999\n'
    + 'control_plane_records|1\nsecurity_attempts|1'), /invalid purge count/);
});

test('the transaction refuses malformed identities, windows and tenants', () => {
  assert.throws(() => retentionTransaction("x' OR 1=1", WINDOW_START, WINDOW_END, []), /Run identity/);
  assert.throws(() => retentionTransaction(RUN_ID, '2026-09-01', WINDOW_END, []), /Window start/);
  assert.throws(() => retentionTransaction(RUN_ID, WINDOW_START, '2026-11-30', []), /Window end/);
  assert.throws(() => retentionTransaction(RUN_ID, WINDOW_START, WINDOW_END, TENANT), /Tenant list/);
});
