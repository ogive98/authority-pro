import assert from 'node:assert/strict';
import { EventEmitter } from 'node:events';
import test from 'node:test';
import {
  FAMILIES, SERIALIZATION, anchorStatement, canonicalLines, canonicalRowsStatement, compareAnchor, digestLines,
  parseAnchorEvidence, parseArguments, requireActivation, snapshotStatement, windowIsValid, withDatabaseSnapshot,
} from './audit-integrity.mjs';

const start = '2026-12-01T00:00:00.000Z';
const end = '2026-12-02T00:00:00.000Z';
const runId = '11111111-2222-3333-4444-555555555555';
const tenant = '22222222-3333-4444-5555-666666666666';
const digest = 'a'.repeat(64);
const snapshot = '00000003-0000001B-1';
const database = 'authority_pro_l07_ui_test';
const anchor = { version: 2, serialization: SERIALIZATION, command: 'anchor', database,
  digest, rowCount: 3, windowStart: start, windowEnd: end };

function snapshotConnection(events, identifier = snapshot) {
  const connection = new EventEmitter();
  connection.connect = async () => { events.push('connect'); };
  connection.query = async (sql) => {
    events.push(sql);
    return { rows: [{ snapshot: identifier }] };
  };
  connection.end = async () => { events.push('end'); };
  return connection;
}

test('only anchor and verify are accepted, on eligible qualification databases', () => {
  assert.deepEqual(
    parseArguments(['anchor', '--database', database, '--window-start', start, '--window-end', end]),
    { command: 'anchor', execute: false, database, windowStart: start, windowEnd: end });
  assert.deepEqual(
    parseArguments(['anchor', '--database', database, '--window-start', start, '--window-end', end, '--execute']),
    { command: 'anchor', execute: true, database, windowStart: start, windowEnd: end });
  assert.deepEqual(
    parseArguments(['verify', '--database', 'authority_pro_l04_audit_test', '--window-start', start,
      '--window-end', end, '--anchor', 'C:\\anchors\\run.json']),
    { command: 'verify', execute: false, database: 'authority_pro_l04_audit_test',
      windowStart: start, windowEnd: end, anchor: 'C:\\anchors\\run.json' });
});

test('the main database and every foreign target are refused', () => {
  for (const value of ['authority_pro', 'postgres', 'authority_pro_restore_drill', 'other']) {
    assert.throws(
      () => parseArguments(['anchor', '--database', value, '--window-start', start, '--window-end', end]),
      /AUDIT_INTEGRITY_REFUSED|not an eligible/);
  }
});

test('mode-specific flags and a bounded ordered window are enforced', () => {
  const base = ['anchor', '--database', database, '--window-start', start, '--window-end', end];
  assert.throws(() => parseArguments(['anchor']), /Choose --database/);
  assert.throws(() => parseArguments(['run', '--database', database]), /choose anchor or verify/);
  assert.throws(() => parseArguments(['anchor', '--database', database]), /window/);
  assert.throws(() => parseArguments(['anchor', '--database', database,
    '--window-start', end, '--window-end', start]), /window/);
  assert.throws(() => parseArguments(['anchor', '--database', database,
    '--window-start', '2026-12-01', '--window-end', end]), /window/);
  assert.throws(() => parseArguments([...base, '--anchor', 'x.json']), /only accepted by verify/);
  assert.throws(() => parseArguments(['verify', '--database', database,
    '--window-start', start, '--window-end', end]), /verify needs --anchor/);
  assert.throws(() => parseArguments(['verify', '--database', database,
    '--window-start', start, '--window-end', end, '--anchor', 'a', '--execute']), /only accepted by anchor/);
  assert.throws(() => parseArguments([...base, '--force']), /Unexpected integrity argument/);
  assert.throws(() => parseArguments([...base, '--database', 'authority_pro_l04_audit_test']), /given once/);
});

test('future windows are refused before database access', () => {
  for (const command of ['anchor', 'verify']) {
    const args = [command, '--database', database, '--window-start', start, '--window-end', end];
    if (command === 'verify') args.push('--anchor', 'reference.json');
    assert.throws(() => parseArguments(args, new Date(start)), /window must be closed/);
    assert.equal(parseArguments(args, new Date(end)).windowEnd, end);
  }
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
      family === 'tenant_records' ? tenant : undefined, snapshot);
    for (const fragment of ['SET LOCAL ROLE authority_pro_owner', `FROM audit.${family}`,
      `occurred_at >= '${start}'`, `occurred_at < '${end}'`, 'ORDER BY occurred_at, record_id',
      'schema_version, metadata, outcome', `'${family}' || '|'`, `SET TRANSACTION SNAPSHOT '${snapshot}'`]) {
      assert.ok(statement.includes(fragment), `Missing ${fragment} in ${family}`);
    }
    assert.ok(!statement.includes('SELECT *'));
  }
  const tenantStatement = canonicalRowsStatement('tenant_records', start, end, tenant, snapshot);
  assert.ok(tenantStatement.includes(`app.tenant_id = '${tenant}'`));
  assert.ok(tenantStatement.includes(`tenant_id = '${tenant}'`));
  assert.ok(!canonicalRowsStatement('control_plane_records', start, end, undefined, snapshot).includes('tenant_id'));
  assert.throws(() => canonicalRowsStatement('tenants', start, end), /Only audit families/);
  assert.throws(() => canonicalRowsStatement('tenant_records', start, end), /Tenant scope/);
  assert.throws(() => canonicalRowsStatement('tenant_records', start, end, "x' OR 1=1"), /Tenant scope/);
  assert.throws(() => canonicalRowsStatement('tenant_records', "x' OR 1=1", end, tenant), /millisecond instants/);
});

test('the canonical stream reads every tenant and the control plane in the same snapshot', () => {
  const second = '33333333-4444-5555-6666-777777777777';
  const runSql = (sql) => {
    assert.ok(sql.startsWith('BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY;'));
    assert.ok(sql.includes(`SET TRANSACTION SNAPSHOT '${snapshot}'`));
    if (sql.includes('SELECT tenant_id FROM tenancy.tenants')) return `${tenant}\n${second}`;
    if (sql.includes(`app.tenant_id = '${tenant}'`)) return 'tenant_records|a';
    if (sql.includes(`app.tenant_id = '${second}'`)) return 'tenant_records|b';
    return 'control_plane_records|c';
  };
  assert.deepEqual(canonicalLines(runSql, start, end, snapshot), {
    lines: ['tenant_records|a', 'tenant_records|b', 'control_plane_records|c'],
    tenantCount: 2,
  });
  assert.throws(() => canonicalLines(() => 'not-a-uuid', start, end, snapshot), /unexpected identifier/);
});

test('windows accept only ordered millisecond UTC instants', () => {
  assert.equal(windowIsValid(start, end), true);
  assert.equal(windowIsValid(end, start), false);
  assert.equal(windowIsValid('2026-12-01T00:00:00Z', end), false);
  assert.equal(windowIsValid(start, undefined), false);
  assert.equal(windowIsValid('2026-02-30T00:00:00.000Z', end), false);
  assert.equal(windowIsValid(start, '2026-12-02T24:00:00.000Z'), false);
  assert.equal(windowIsValid('2024-02-29T00:00:00.000Z', end), true);
});

test('the canonical row preserves field boundaries, nulls and embedded newlines', () => {
  const statement = canonicalRowsStatement('tenant_records', start, end, tenant, snapshot);
  assert.ok(statement.includes('jsonb_build_array('));
  assert.ok(statement.includes('outcome'));
  assert.ok(!statement.includes('coalesce('));
  assert.ok(!statement.includes("target_type || '|' || target_id"));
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
  assert.ok(statement.includes(`VALUES ('${runId}', 'audit.integrity.anchored'`),
    'The inserted record must have the identity declared in the evidence');
  assert.throws(() => anchorStatement("x' OR 1=1", digest, 1, start, end), /Run identity/);
  assert.throws(() => anchorStatement(runId, 'xyz', 1, start, end), /sha256/);
  assert.throws(() => anchorStatement(runId, digest, -1, start, end), /Row count/);
  assert.throws(() => anchorStatement(runId, digest, 1.5, start, end), /Row count/);
  assert.throws(() => anchorStatement(runId, digest, 1, end, start), /window/);
});

test('an anchor file is parsed strictly and compared field by field', () => {
  const reference = { database, digest, rowCount: 3, windowStart: start, windowEnd: end };
  assert.deepEqual(parseAnchorEvidence(JSON.stringify(anchor)), reference);
  assert.throws(() => parseAnchorEvidence('not json'), /not JSON/);
  assert.throws(() => parseAnchorEvidence(JSON.stringify({ ...anchor, digest: 'xyz' })), /digest/);
  assert.throws(() => parseAnchorEvidence(JSON.stringify({ ...anchor, rowCount: -1 })), /row count/);
  assert.throws(() => parseAnchorEvidence(JSON.stringify({ ...anchor, windowStart: end, windowEnd: start })), /window/);
  assert.deepEqual(compareAnchor(reference, { ...reference }), { equal: true, drifts: [] });
  assert.deepEqual(compareAnchor(reference, { ...reference, digest: 'b'.repeat(64) }),
    { equal: false, drifts: ['digest'] });
  assert.deepEqual(compareAnchor(reference, { ...reference, rowCount: 4 }),
    { equal: false, drifts: ['rowCount'] });
  assert.deepEqual(compareAnchor(reference, { ...reference, windowEnd: '2026-12-03T00:00:00.000Z' }),
    { equal: false, drifts: ['windowEnd'] });
  assert.deepEqual(compareAnchor(reference, { ...reference, database: 'authority_pro_l04_audit_test' }),
    { equal: false, drifts: ['database'] });
});

test('anchors cannot silently change database, format or evidence kind', () => {
  for (const [change, message] of [
    [{ version: 1 }, /version/], [{ serialization: 'delimiter-v1' }, /serialization/],
    [{ command: 'verify' }, /must be an anchor/], [{ database: 'authority_pro' }, /database/],
    [{ database: undefined }, /database/],
  ]) {
    assert.throws(() => parseAnchorEvidence(JSON.stringify({ ...anchor, ...change })), message);
  }
});

test('a snapshot identifier cannot inject SQL or be omitted', () => {
  assert.equal(snapshotStatement('SELECT 1', snapshot),
    `BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY; SET TRANSACTION SNAPSHOT '${snapshot}'; SELECT 1; COMMIT;`);
  for (const invalid of [undefined, '', "x'; COMMIT; --", '00000003-0000001B-1\n']) {
    assert.throws(() => snapshotStatement('SELECT 1', invalid), /DATABASE_SNAPSHOT_INVALID/);
  }
});

test('the exporter stays open until every snapshot consumer completes', async () => {
  const events = [];
  const result = await withDatabaseSnapshot(snapshotConnection(events), async (value) => {
    assert.equal(value, snapshot);
    assert.ok(!events.includes('COMMIT') && !events.includes('end'));
    events.push('consume');
    return 42;
  });
  assert.equal(result, 42);
  assert.deepEqual(events, ['connect', 'BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY',
    'SELECT pg_export_snapshot() AS snapshot', 'consume', 'COMMIT', 'end']);
});

test('consumer failures release the snapshot without committing', async () => {
  const events = [];
  await assert.rejects(withDatabaseSnapshot(snapshotConnection(events), () => {
    throw new Error('consumer failed');
  }), /consumer failed/);
  assert.equal(events.at(-1), 'end');
  assert.ok(!events.includes('COMMIT'));
});

test('invalid snapshots and a lost exporter cannot produce a successful result', async () => {
  const invalidEvents = [];
  await assert.rejects(withDatabaseSnapshot(snapshotConnection(invalidEvents, 'bad'), () => {
    assert.fail('must not consume an invalid snapshot');
  }), /DATABASE_SNAPSHOT_INVALID/);
  assert.equal(invalidEvents.at(-1), 'end');
  const events = [];
  const connection = snapshotConnection(events);
  await assert.rejects(withDatabaseSnapshot(connection, () => {
    connection.emit('error', new Error('connection lost'));
    return 'must not succeed';
  }), /DATABASE_SNAPSHOT_LOST/);
  assert.equal(events.at(-1), 'end');
  assert.ok(!events.includes('COMMIT'));
});
