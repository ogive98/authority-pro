import assert from 'node:assert/strict';
import test from 'node:test';
import {
  FAMILIES, anchorStatement, canonicalLines, canonicalRowsStatement, compareAnchor, digestLines,
  parseAnchorEvidence, parseArguments, requireActivation, windowIsValid,
} from './audit-integrity.mjs';

const start = '2026-12-01T00:00:00.000Z';
const end = '2026-12-02T00:00:00.000Z';
const runId = '11111111-2222-3333-4444-555555555555';
const tenant = '22222222-3333-4444-5555-666666666666';
const digest = 'a'.repeat(64);

test('only anchor and verify are accepted, on eligible qualification databases', () => {
  assert.deepEqual(
    parseArguments(['anchor', '--database', 'authority_pro_l07_ui_test',
      '--window-start', start, '--window-end', end]),
    { command: 'anchor', execute: false, database: 'authority_pro_l07_ui_test', windowStart: start, windowEnd: end });
  assert.deepEqual(
    parseArguments(['anchor', '--database', 'authority_pro_l07_ui_test', '--window-start', start,
      '--window-end', end, '--execute']),
    { command: 'anchor', execute: true, database: 'authority_pro_l07_ui_test', windowStart: start, windowEnd: end });
  assert.deepEqual(
    parseArguments(['verify', '--database', 'authority_pro_l04_audit_test', '--window-start', start,
      '--window-end', end, '--anchor', 'C:\\anchors\\run.json']),
    { command: 'verify', execute: false, database: 'authority_pro_l04_audit_test',
      windowStart: start, windowEnd: end, anchor: 'C:\\anchors\\run.json' });
});

test('the main database and every foreign target are refused', () => {
  for (const database of ['authority_pro', 'postgres', 'authority_pro_restore_drill', 'other']) {
    assert.throws(
      () => parseArguments(['anchor', '--database', database, '--window-start', start, '--window-end', end]),
      /AUDIT_INTEGRITY_REFUSED|not an eligible/);
  }
});

test('mode-specific flags and a bounded ordered window are enforced', () => {
  const base = ['anchor', '--database', 'authority_pro_l07_ui_test', '--window-start', start, '--window-end', end];
  assert.throws(() => parseArguments(['anchor']), /Choose --database/);
  assert.throws(() => parseArguments(['run', '--database', 'authority_pro_l07_ui_test']), /choose anchor or verify/);
  assert.throws(() => parseArguments(['anchor', '--database', 'authority_pro_l07_ui_test']), /window/);
  assert.throws(() => parseArguments(['anchor', '--database', 'authority_pro_l07_ui_test',
    '--window-start', end, '--window-end', start]), /window/);
  assert.throws(() => parseArguments(['anchor', '--database', 'authority_pro_l07_ui_test',
    '--window-start', '2026-12-01', '--window-end', end]), /window/);
  assert.throws(() => parseArguments([...base, '--anchor', 'x.json']), /only accepted by verify/);
  assert.throws(() => parseArguments(['verify', '--database', 'authority_pro_l07_ui_test',
    '--window-start', start, '--window-end', end]), /verify needs --anchor/);
  assert.throws(() => parseArguments(['verify', '--database', 'authority_pro_l07_ui_test',
    '--window-start', start, '--window-end', end, '--anchor', 'a', '--execute']), /only accepted by anchor/);
  assert.throws(() => parseArguments([...base, '--force']), /Unexpected integrity argument/);
  assert.throws(() => parseArguments([...base, '--database', 'authority_pro_l04_audit_test']), /given once/);
});

test('anchoring stays disabled until the owner activates it explicitly', () => {
  assert.equal(requireActivation(false, {}), false);
  assert.throws(() => requireActivation(true, {}), /AUDIT_INTEGRITY_DISABLED/);
  assert.throws(() => requireActivation(true, { AUTHORITY_PRO_AUDIT_INTEGRITY: 'yes' }), /AUDIT_INTEGRITY_DISABLED/);
  assert.equal(requireActivation(true, { AUTHORITY_PRO_AUDIT_INTEGRITY: 'execute' }), true);
});

test('the canonical statement scopes one family, one window and a stable order', () => {
  for (const family of FAMILIES) {
    const statement = canonicalRowsStatement(family, start, end,
      family === 'tenant_records' ? tenant : undefined);
    for (const fragment of ['SET LOCAL ROLE authority_pro_owner', `FROM audit.${family}`,
      `occurred_at >= '${start}'`, `occurred_at < '${end}'`, 'ORDER BY occurred_at, record_id',
      'metadata::text', `'${family}' || '|'`]) {
      assert.ok(statement.includes(fragment), `Missing ${fragment} in ${family}`);
    }
    assert.ok(!statement.includes('SELECT *'));
  }
  const tenantStatement = canonicalRowsStatement('tenant_records', start, end, tenant);
  assert.ok(tenantStatement.includes(`app.tenant_id = '${tenant}'`));
  assert.ok(tenantStatement.includes(`tenant_id = '${tenant}'`));
  assert.ok(!canonicalRowsStatement('control_plane_records', start, end).includes('tenant_id'));
  assert.throws(() => canonicalRowsStatement('tenants', start, end), /Only audit families/);
  assert.throws(() => canonicalRowsStatement('tenant_records', start, end), /Tenant scope/);
  assert.throws(() => canonicalRowsStatement('tenant_records', start, end, "x' OR 1=1"), /Tenant scope/);
  assert.throws(() => canonicalRowsStatement('tenant_records', "x' OR 1=1", end, tenant), /millisecond instants/);
});

test('the canonical stream lists every tenant before the control plane', () => {
  const second = '33333333-4444-5555-6666-777777777777';
  const runSql = (sql) => {
    if (sql.startsWith('SELECT tenant_id FROM tenancy.tenants')) return `${tenant}\n${second}`;
    if (sql.includes(`app.tenant_id = '${tenant}'`)) return 'tenant_records|a';
    if (sql.includes(`app.tenant_id = '${second}'`)) return 'tenant_records|b';
    return 'control_plane_records|c';
  };
  assert.deepEqual(canonicalLines(runSql, start, end), {
    lines: ['tenant_records|a', 'tenant_records|b', 'control_plane_records|c'],
    tenantCount: 2,
  });
  assert.throws(() => canonicalLines(() => 'not-a-uuid', start, end), /unexpected identifier/);
});

test('windows accept only ordered millisecond UTC instants', () => {
  assert.equal(windowIsValid(start, end), true);
  assert.equal(windowIsValid(end, start), false);
  assert.equal(windowIsValid('2026-12-01T00:00:00Z', end), false);
  assert.equal(windowIsValid(start, undefined), false);
});

test('the digest is deterministic, order-sensitive and changes with any row', () => {
  assert.equal(digestLines([]), 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855');
  const rows = ['tenant_records|a', 'tenant_records|b'];
  assert.equal(digestLines(rows), digestLines([...rows]));
  assert.notEqual(digestLines(rows), digestLines([...rows].reverse()));
  assert.notEqual(digestLines(rows), digestLines(['tenant_records|a', 'tenant_records|c']));
  assert.throws(() => digestLines('x'), /array of canonical lines/);
});

test('an anchor is one bounded control-plane record with the approved metadata', () => {
  const statement = anchorStatement(runId, digest, 12, start, end);
  for (const fragment of ['SET LOCAL ROLE authority_pro_owner', "'audit.integrity.anchored'",
    "'service', 'integrity'", `'${runId}'`, ', 2, ', `"digest":"${digest}"`, '"rowCount":12',
    `"windowStart":"${start}"`, `"windowEnd":"${end}"`]) {
    assert.ok(statement.includes(fragment), `Missing ${fragment}`);
  }
  assert.ok(!statement.includes('tenant_id'));
  assert.throws(() => anchorStatement("x' OR 1=1", digest, 1, start, end), /Run identity/);
  assert.throws(() => anchorStatement(runId, 'xyz', 1, start, end), /sha256/);
  assert.throws(() => anchorStatement(runId, digest, -1, start, end), /Row count/);
  assert.throws(() => anchorStatement(runId, digest, 1.5, start, end), /Row count/);
  assert.throws(() => anchorStatement(runId, digest, 1, end, start), /window/);
});

test('an anchor file is parsed strictly and compared field by field', () => {
  const evidence = JSON.stringify({
    digest, rowCount: 3, windowStart: start, windowEnd: end, families: {}, runId,
  });
  assert.deepEqual(parseAnchorEvidence(evidence), { digest, rowCount: 3, windowStart: start, windowEnd: end });
  assert.throws(() => parseAnchorEvidence('not json'), /not JSON/);
  assert.throws(() => parseAnchorEvidence(JSON.stringify({ digest: 'xyz', rowCount: 1,
    windowStart: start, windowEnd: end })), /digest/);
  assert.throws(() => parseAnchorEvidence(JSON.stringify({ digest, rowCount: -1,
    windowStart: start, windowEnd: end })), /row count/);
  assert.throws(() => parseAnchorEvidence(JSON.stringify({ digest, rowCount: 1,
    windowStart: end, windowEnd: start })), /window/);
  const reference = { digest, rowCount: 3, windowStart: start, windowEnd: end };
  assert.deepEqual(compareAnchor(reference, { ...reference }), { equal: true, drifts: [] });
  assert.deepEqual(compareAnchor(reference, { ...reference, digest: 'b'.repeat(64) }),
    { equal: false, drifts: ['digest'] });
  assert.deepEqual(compareAnchor(reference, { ...reference, rowCount: 4 }),
    { equal: false, drifts: ['rowCount'] });
  assert.deepEqual(compareAnchor(reference, { ...reference, windowEnd: '2026-12-03T00:00:00.000Z' }),
    { equal: false, drifts: ['windowEnd'] });
});
