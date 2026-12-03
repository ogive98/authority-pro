import assert from 'node:assert/strict';
import test from 'node:test';
import {
  ELIGIBLE_DATABASES, RETENTION_DAYS, countStatement, cutoffExpression, deleteGlobalStatement,
  deleteStatement, enumerationStatement, globalCountStatement, orphanCountStatement, parseArguments,
  requireActivation, retentionEvidenceStatement,
} from './audit-retention.mjs';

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

test('statements only touch allowlisted audit tables', () => {
  assert.match(countStatement('tenant_records'), /FROM audit\.tenant_records/);
  assert.match(countStatement('security_attempts'), /FROM audit\.security_attempts/);
  assert.throws(() => countStatement('tenants'), /Only audit tables/);
  assert.throws(() => countStatement('users'), /Only audit tables/);
});

test('tenant purge carries forced-row-security context and a uuid tenant', () => {
  const tenant = '11111111-2222-3333-4444-555555555555';
  const statement = deleteStatement('tenant_records', tenant);
  for (const fragment of ['SET LOCAL ROLE authority_pro_owner', `app.tenant_id = '${tenant}'`,
    'app.user_id', "interval '90 days'", 'RETURNING 1', `tenant_id = '${tenant}'`]) {
    assert.ok(statement.includes(fragment), `Missing ${fragment}`);
  }
  assert.throws(() => deleteStatement('tenant_records', "x' OR 1=1"), /Tenant scope/);
  assert.throws(() => deleteStatement('tenants', tenant), /Only audit tables/);
});

test('unscoped tables purge globally and never accept a tenant clause', () => {
  for (const table of ['control_plane_records', 'security_attempts']) {
    const statement = deleteGlobalStatement(table);
    assert.ok(statement.includes(`FROM audit.${table}`));
    assert.ok(!statement.includes('tenant_id'));
  }
  assert.throws(() => deleteGlobalStatement('tenant_records'), /Only unscoped audit tables/);
});

test('unscoped counts run under the owner role without a tenant clause', () => {
  for (const table of ['control_plane_records', 'security_attempts']) {
    const statement = globalCountStatement(table);
    assert.ok(statement.includes('SET LOCAL ROLE authority_pro_owner'));
    assert.ok(statement.includes(`count(*) FROM audit.${table}`));
    assert.ok(!statement.includes('tenant_id'));
    assert.ok(!statement.includes('DELETE'));
  }
  assert.throws(() => globalCountStatement('tenant_records'), /Only unscoped audit tables/);
});

test('an activated run appends one bounded retention evidence record', () => {
  const runId = '11111111-2222-3333-4444-555555555555';
  const statement = retentionEvidenceStatement(runId, '2026-09-01T00:00:00.000Z',
    '2026-11-30T00:00:00.000Z', 12);
  for (const fragment of ['SET LOCAL ROLE authority_pro_owner', "'audit.retention.executed'",
    "'service', 'retention'", `'${runId}'`, '"policyRevision":1', '"removedCount":12',
    '"windowStart":"2026-09-01T00:00:00.000Z"', '"windowEnd":"2026-11-30T00:00:00.000Z"']) {
    assert.ok(statement.includes(fragment), `Missing ${fragment}`);
  }
  assert.ok(!statement.includes('tenant_id'));
  assert.throws(() => retentionEvidenceStatement("x' OR 1=1", '2026-09-01T00:00:00.000Z',
    '2026-11-30T00:00:00.000Z', 1), /Run identity/);
  assert.throws(() => retentionEvidenceStatement(runId, '2026-09-01', '2026-11-30T00:00:00.000Z', 1),
    /Window start/);
  assert.throws(() => retentionEvidenceStatement(runId, '2026-09-01T00:00:00.000Z',
    '2026-11-30T00:00:00.000Z', -1), /Removed count/);
  assert.throws(() => retentionEvidenceStatement(runId, '2026-09-01T00:00:00.000Z',
    '2026-11-30T00:00:00.000Z', 1.5), /Removed count/);
});
