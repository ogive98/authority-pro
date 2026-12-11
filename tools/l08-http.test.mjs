import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import {
  BOOT_REFUSALS, CATALOGUE_FAULTS, COMMIT_FAULT_SCHEMA, COMMIT_FAULT_TRIGGER, DATABASE, FAULT_SCHEMA, FAULT_TRIGGER,
  L05_POOL_CHECKS, SESSION_PRIVILEGES, SESSION_ROLE, SESSION_TABLES, TIMEOUT_LOCK_SQL, catalogueFaultEntry, catalogueFaultVerdict,
  ownedStopVerdict, selectL05PoolEvidence, validatePackagedReceipt,
  payloadRecoveryVerdict, timeoutFaultVerdict,
  clockValues, connectionOptions, createClient, flywayChecksum, main, matrixOptions, mutateCatalogueDescriptor,
  parseArguments, recordCheck, retireFixtures, retentionControls, retentionDeleted, seedFixtures, sessionControls,
  sessionIdentifier, sessionPrivileges, summarizeItems, transaction, validateActor, validateEnvironment,
  validateEvidence, validateFaultResidue, validateListener, validatePhaseA, validateQuietTarget, validateRetentionCounts,
  waitExit,
} from './l08-http.mjs';

const args = ['run', '--database', DATABASE, '--phase-a', 'run-20261208T100218Z', '--confirm-disposable'];
const actor = { id: '00000000-0000-4000-8000-000000000001', login: 'l08-test-1' };
const fixture = { owner: actor };
const session = '00000000-0000-4000-8000-000000000002';
const cookie = Buffer.from(session).toString('base64');
const csrf = '00000000-0000-4000-8000-000000000003';
const phaseHeader = { version: 1, kind: 'l08-increment1-inputs', target: { database: DATABASE,
  container: 'authority-pro-postgres', containerId: 'a'.repeat(64) }, artifacts: { backendJar: { sha256: 'b'.repeat(64) } } };
const phaseItems = { items: { 14: { status: 'PASS', values: { database: DATABASE, appliedMigrations: 10, newMigrations: 0,
  marker: 'l07-ui-00000000-0000-4000-8000-000000000001' } } } };

function response(status = 204, body, cookies = []) {
  const headers = new Headers();
  for (const line of cookies) headers.append('Set-Cookie', line);
  return new Response(body === undefined ? null : JSON.stringify(body), { status, headers });
}

test('L08 CLI requires the exact disposable acknowledgement before any side effect', async () => {
  assert.deepEqual(parseArguments(args), { command: 'run', database: DATABASE, phaseA: 'run-20261208T100218Z' });
  assert.throws(() => parseArguments(args.slice(0, -1)), /EXPLICIT_CONFIRMATION_REQUIRED/);
  await assert.rejects(main(args.slice(0, -1)), /EXPLICIT_CONFIRMATION_REQUIRED/);
  for (const extra of [[], [...args, '--force'], ['run'], ['verify', ...args.slice(1)]]) assert.throws(() => parseArguments(extra));
});

test('L08 plan is read-only and cannot acknowledge a run', () => {
  assert.equal(parseArguments(['plan', ...args.slice(1, -1)]).command, 'plan');
  assert.throws(() => parseArguments(['plan', ...args.slice(1)]), /EXPLICIT_CONFIRMATION_REQUIRED/);
});

test('L08 rejects main, retained foreign targets, remote targets and path traversal', () => {
  for (const database of ['authority_pro', 'postgres', 'authority_pro_l05_identity_test', '', 'x;DROP DATABASE x']) {
    assert.throws(() => parseArguments(['run', '--database', database, ...args.slice(3)]), /DATABASE_SELECTION_INVALID/);
    assert.throws(() => connectionOptions(database, 'authority_pro_operator', 'not-used'), /DATABASE_SELECTION_INVALID/);
  }
  for (const phase of ['../run-20261208T100218Z', 'run-../../x', 'C:/tmp/file', 'run-now']) {
    assert.throws(() => parseArguments([...args.slice(0, 4), phase, args[5]]), /PHASE_A_INVALID/);
  }
});

test('L08 connections fix loopback, port and target; elevated reads are read-only', () => {
  const options = connectionOptions(DATABASE, 'authority_pro_operator', 'not-used');
  assert.equal(options.host, '127.0.0.1');
  assert.equal(options.port, 5434);
  assert.equal(options.database, DATABASE);
  assert.match(options.options, /default_transaction_read_only=on/);
  assert.match(options.options, /row_security=on/);
  assert.match(options.options, /lock_timeout=2000/);
  assert.throws(() => connectionOptions(DATABASE, 'postgres', 'not-used'), /DATABASE_ROLE_INVALID/);
});

test('L08 refuses inherited DB, Spring, JVM, Node and Compose overrides', () => {
  validateEnvironment({ PATH: 'x', JAVA_HOME: 'portable-jdk' });
  for (const key of ['AUTHORITY_PRO_DATABASE', 'SPRING_PROFILES_ACTIVE', 'PGHOST', 'DB_URL', 'DATABASE_URL', 'SERVER_PORT',
    'MANAGEMENT_PORT', 'COMPOSE_PROJECT_NAME', 'JAVA_TOOL_OPTIONS', '_JAVA_OPTIONS', 'NODE_OPTIONS', 'NODE_PATH']) {
    assert.throws(() => validateEnvironment({ [key]: 'x' }), /ENVIRONMENT_OVERRIDE_REFUSED/);
  }
});

test('proxy environment and Node preloads cannot redirect authenticated loopback calls', () => {
  for (const key of ['NODE_USE_ENV_PROXY', 'HTTP_PROXY', 'HTTPS_PROXY', 'ALL_PROXY', 'http_proxy', 'https_proxy']) {
    assert.throws(() => validateEnvironment({ [key]: 'http://proxy.invalid' }, []), /ENVIRONMENT_OVERRIDE_REFUSED/);
  }
  for (const arg of ['--use-env-proxy', '--use-env-proxy=1', '--require=file', '--import=file', '--loader=file', '-r']) {
    assert.throws(() => validateEnvironment({}, [arg]), /NODE_RUNTIME_OVERRIDE_REFUSED/);
  }
});

test('retained sessions and concurrent clients refuse launch before any fixture mutation', () => {
  validateQuietTarget(0, 0, 0);
  assert.throws(() => validateQuietTarget(0, 0, 1), /PREEXISTING_THROTTLE_REFUSED/);
  for (const count of [1, 100, NaN, undefined, '0']) assert.throws(() => validateQuietTarget(count, 0), /PREEXISTING_SESSIONS_REFUSED/);
  for (const count of [1, 100, NaN, undefined]) assert.throws(() => validateQuietTarget(0, count), /CONCURRENT_DATABASE_CLIENT_REFUSED/);
});

test('a leftover audit fault schema or trigger refuses instead of being dropped', () => {
  validateFaultResidue(0, 0);
  assert.throws(() => validateFaultResidue(1, 0), /AUDIT_FAULT_RESIDUE/);
  assert.throws(() => validateFaultResidue(0, 1), /AUDIT_FAULT_RESIDUE/);
});

test('items 8, 9 and 10 are recordable while excluded items stay refused', () => {
  const checks = [];
  const writes = [];
  const write = (path, value) => writes.push({ path, value });
  for (const item of [8, 9, 10]) recordCheck({ item, name: `item-${item}`, status: 'PASS' }, checks, write);
  assert.equal(writes.length, 3);
  for (const item of [11, 13, 14]) {
    assert.throws(() => recordCheck({ item, name: 'excluded', status: 'PASS' }, checks, write), /CHECK_RECORD_INVALID/);
  }
});

test('recording FAIL persists its evidence and aborts even if a caller forgets to throw', () => {
  const checks = [];
  const writes = [];
  assert.throws(() => recordCheck({ item: 3, name: 'expired', status: 'FAIL' }, checks,
    (path, value) => writes.push({ path, value })), /CHECK_FAILED/);
  assert.equal(writes.length, 1);
  assert.equal(checks[0].status, 'FAIL');
  assert.equal(writes[0].path, 'check-0001.json');
});

test('L08 requires actual phase A evidence and its exact retained marker', () => {
  assert.equal(validatePhaseA(phaseHeader, phaseItems), phaseItems.items[14].values.marker);
  for (const patch of [{ status: 'NOT RUN' }, { values: { ...phaseItems.items[14].values, appliedMigrations: 9 } },
    { values: { ...phaseItems.items[14].values, database: 'authority_pro' } }]) {
    assert.throws(() => validatePhaseA(phaseHeader, { items: { 14: { ...phaseItems.items[14], ...patch } } }), /PHASE_A_MIGRATIONS_INVALID/);
  }
  assert.throws(() => validatePhaseA({ ...phaseHeader, target: { ...phaseHeader.target, database: 'authority_pro' } }, phaseItems), /DATABASE_SELECTION_INVALID/);
  assert.throws(() => validatePhaseA({ ...phaseHeader, artifacts: {} }, phaseItems), /PHASE_A_ARTIFACT_INVALID/);
});

test('Flyway checksum removes line separators and BOM, retaining signed CRC32', () => {
  assert.equal(flywayChecksum('123456789'), -873187034);
  assert.equal(flywayChecksum('\uFEFFSELECT 1;\r\nSELECT 2;\r\n'), flywayChecksum('SELECT 1;\nSELECT 2;\n'));
  assert.notEqual(flywayChecksum('SELECT 1;'), flywayChecksum('SELECT 2;'));
});

test('absolute expiry clock keeps recent activity for before, at and after', () => {
  for (const offsetMs of [-5000, 0, 5000]) {
    const time = clockValues(100000000, { kind: 'absolute', offsetMs });
    assert.equal(time.creationTime + 28800000, 100000000 - offsetMs);
    assert.equal(time.lastAccessTime, 99999000);
    assert.ok(time.expiryTime > time.referenceTime);
  }
});

test('idle expiry clock is independent of the absolute lifetime', () => {
  for (const offsetMs of [-5000, 0, 5000]) {
    const time = clockValues(100000000, { kind: 'idle', offsetMs });
    assert.equal(time.expiryTime, 100000000 - offsetMs);
    assert.ok(time.creationTime + 28800000 > time.referenceTime);
    assert.equal(time.maxInactiveInterval, 1800);
  }
  for (const value of [NaN, Infinity, 0]) assert.throws(() => clockValues(value, { kind: 'idle', offsetMs: 0 }), /CLOCK_INVALID/);
  assert.throws(() => clockValues(100000000, { kind: 'absolute', offsetMs: -1 }), /CLOCK_CASE_INVALID/);
});

test('fixture controls reject other actors and malformed identifiers', () => {
  validateActor(fixture, actor);
  assert.throws(() => validateActor(fixture, { ...actor, login: 'foreign' }), /FIXTURE_OWNERSHIP_REFUSED/);
  assert.throws(() => validateActor(fixture, { ...actor, id: session }), /FIXTURE_OWNERSHIP_REFUSED/);
  assert.throws(() => validateActor({}, actor), /FIXTURE_OWNERSHIP_REFUSED/);
});

test('session cookie decoding only accepts UUID credentials, never an SQL fragment', () => {
  assert.equal(sessionIdentifier(cookie), session);
  for (const value of [undefined, '', Buffer.from("x' OR true").toString('base64'), 'a'.repeat(500)]) {
    assert.throws(() => sessionIdentifier(value), /SESSION_COOKIE_INVALID/);
  }
});

test('evidence refuses credential fields recursively and known secret values', () => {
  for (const key of ['password', 'password_hash', 'Cookie', 'sessionId', 'session_id', 'reference', 'token', 'attribute_bytes']) {
    assert.throws(() => validateEvidence({ nested: [{ [key]: 'hidden' }] }), /EVIDENCE_SECRET_REFUSED/);
  }
  for (const text of ['Bearer test', 'AUTHORITY_PRO_SESSION=test', '$2b$12$abcdef', 'XSRF-TOKEN=test']) {
    assert.throws(() => validateEvidence({ observed: text }), /EVIDENCE_SECRET_REFUSED/);
  }
  assert.throws(() => validateEvidence({ data: cookie }, [cookie]), /EVIDENCE_SECRET_REFUSED/);
  assert.doesNotThrow(() => validateEvidence({ cookies: [{ name: 'AUTHORITY_PRO_SESSION', httpOnly: true }], status: 401 }));
});

test('HTTP client sends requests only to the fixed loopback and never follows redirects', async () => {
  let called = 0;
  const client = createClient({ fetchImpl: async (url, options) => {
    called++;
    assert.equal(url, 'http://127.0.0.1:8080/api/v1/auth/csrf');
    assert.equal(options.redirect, 'error');
    return response();
  } });
  for (const path of ['https://example.invalid/api/v1/auth/csrf', '//example.invalid', '/api/v1/../secret', '/api/v1/a#fragment']) {
    await assert.rejects(client.request('GET', path), /HTTP_PATH_INVALID/);
  }
  assert.equal(called, 0);
  assert.equal((await client.request('GET', '/api/v1/auth/csrf')).status, 204);
});

test('HTTP client prevents cookie, host and token injection from caller headers', async () => {
  const client = createClient({ fetchImpl: async () => assert.fail('no request expected') });
  for (const header of ['Host', 'Cookie', 'Authorization', 'X-XSRF-TOKEN']) {
    await assert.rejects(client.request('GET', '/api/v1/auth/me', { headers: { [header]: 'x' } }), /HTTP_HEADER_OVERRIDE_REFUSED/);
  }
});

test('a supplied session identifier is never adopted and login issues a different one', async () => {
  const forged = Buffer.from('00000000-0000-4000-8000-00000000000f').toString('base64');
  const sent = [];
  const client = createClient({ forgedSession: forged, fetchImpl: async (_url, options) => {
    sent.push(options.headers);
    return sent.length === 1
      ? response(204, undefined, [`XSRF-TOKEN=${csrf}; Path=/`])
      : response(204, undefined, [`AUTHORITY_PRO_SESSION=${cookie}; Path=/; HttpOnly; SameSite=Lax`]);
  } });
  await client.request('GET', '/api/v1/auth/csrf');
  assert.equal(sent[0].get('Cookie'), `AUTHORITY_PRO_SESSION=${forged}`);
  await client.request('POST', '/api/v1/auth/login', { body: { login: 'l08-test-1', password: 'test-password' } });
  assert.equal(sent[1].get('Cookie'), `XSRF-TOKEN=${csrf}; AUTHORITY_PRO_SESSION=${forged}`);
  assert.equal(client.lastSessionCookie(), cookie);
  assert.notEqual(client.lastSessionCookie(), forged);
  const probe = createClient({ forgedSession: forged, fetchImpl: async (_url, options) => {
    assert.equal(options.headers.get('Cookie'), `AUTHORITY_PRO_SESSION=${forged}`);
    return response(401, { code: 'AUTHENTICATION_REQUIRED' });
  } });
  assert.equal((await probe.request('GET', '/api/v1/auth/me')).status, 401);
  assert.throws(() => createClient({ forgedSession: '' }), /SESSION_COOKIE_INVALID/);
});

test('owned stop reports pass only with confirmed exits and a free port', () => {
  assert.equal(ownedStopVerdict([{ status: 'stopped', exitCode: 0, signalCode: null, portFree: true }], true).pass, true);
  assert.equal(ownedStopVerdict([{ status: 'forced', exitCode: null, signalCode: 'SIGKILL', portFree: true }], true).pass, true);
  assert.equal(ownedStopVerdict([{ status: 'already-exited', exitCode: 0 }], true).pass, true);
  assert.equal(ownedStopVerdict([{ status: 'forced-unconfirmed' }], true).pass, false);
  assert.equal(ownedStopVerdict([{ status: 'stopped' }], false).pass, false);
  assert.equal(ownedStopVerdict([], true).pass, false);
  assert.deepEqual(ownedStopVerdict([{ status: 'stopped', portFree: true }], true).observed,
    { stops: [{ status: 'stopped', exitCode: null, signalCode: null, portFree: true }], finalPortFree: true });
});

test('the packaged receipt must pin the exact frozen JAR before the CLI revocation runs', () => {
  validatePackagedReceipt(`${'a'.repeat(64)}\n`, 'a'.repeat(64));
  validatePackagedReceipt('a'.repeat(64), 'a'.repeat(64));
  for (const receipt of ['', 'not-a-digest', `${'a'.repeat(64)}\n${'b'.repeat(64)}`, 'a'.repeat(63)]) {
    assert.throws(() => validatePackagedReceipt(receipt, 'a'.repeat(64)), /PACKAGED_RECEIPT_DRIFT/);
  }
  assert.throws(() => validatePackagedReceipt(`${'a'.repeat(64)}\n`, 'b'.repeat(64)), /PACKAGED_RECEIPT_DRIFT/);
});

test('the pool-scope cross-reference accepts only a complete unchanged L05 run, newest first', () => {
  const complete = { file: 'tmp/l05-identity/run-b.json', value: { database: 'authority_pro_l05_identity_test',
    createdAt: '2026-11-28T10:45:05.355Z', runId: 'b', checks: [...L05_POOL_CHECKS], mainDatabaseUnchanged: true } };
  const older = { file: 'tmp/l05-identity/run-a.json', value: { ...complete.value, runId: 'a',
    createdAt: '2026-11-27T10:45:05.355Z' } };
  const changed = { file: 'tmp/l05-identity/run-c.json', value: { ...complete.value, runId: 'c',
    createdAt: '2026-11-29T10:45:05.355Z', mainDatabaseUnchanged: false } };
  const partial = { file: 'tmp/l05-identity/run-d.json', value: { ...complete.value, runId: 'd',
    createdAt: '2026-11-30T10:45:05.355Z', checks: [L05_POOL_CHECKS[0]] } };
  const foreign = { file: 'tmp/l05-identity/run-e.json', value: { ...complete.value, runId: 'e',
    createdAt: '2026-12-01T10:45:05.355Z', database: 'authority_pro_l05_other_test' } };
  assert.equal(selectL05PoolEvidence([older, complete, changed, partial, foreign])?.value.runId, 'b');
  assert.equal(selectL05PoolEvidence([partial, changed, foreign]), null);
  assert.equal(selectL05PoolEvidence([]), null);
});

test('HTTP client retains credentials only in memory and returns value-free cookie metadata', async () => {
  const secrets = [];
  let calls = 0;
  const client = createClient({ secrets, fetchImpl: async (_url, options) => {
    if (++calls === 1) return response(204, undefined, [`AUTHORITY_PRO_SESSION=${cookie}; Path=/; HttpOnly; SameSite=Lax`, `XSRF-TOKEN=${csrf}; Path=/; SameSite=Lax`]);
    assert.equal(options.headers.get('Cookie'), `AUTHORITY_PRO_SESSION=${cookie}; XSRF-TOKEN=${csrf}`);
    assert.equal(options.headers.get('X-XSRF-TOKEN'), csrf);
    return response(204);
  } });
  const result = await client.request('GET', '/api/v1/auth/csrf');
  assert.equal(result.cookies[0].httpOnly, true);
  assert.equal(result.cookies[0].sameSite, 'Lax');
  assert.equal(result.cookies[0].secure, false);
  assert.ok(secrets.includes(cookie));
  assert.ok(secrets.includes(session));
  assert.throws(() => validateEvidence({ observed: session }, secrets), /EVIDENCE_SECRET_REFUSED/);
  assert.equal(client.cookie('AUTHORITY_PRO_SESSION'), cookie);
  assert.doesNotMatch(JSON.stringify(result.cookies), new RegExp(cookie));
  await client.request('POST', '/api/v1/auth/logout');
});

test('HTTP client deletes cleared cookies and implements absent and invalid CSRF', async () => {
  const headers = [];
  const client = createClient({ fetchImpl: async (_url, options) => {
    headers.push(options.headers);
    return response(204, undefined, headers.length === 1 ? [`XSRF-TOKEN=${csrf}; Path=/`] : ['XSRF-TOKEN=; Max-Age=0; Path=/']);
  } });
  await client.request('GET', '/api/v1/auth/csrf');
  await client.request('POST', '/api/v1/auth/logout', { csrf: 'missing' });
  assert.equal(headers[1].has('X-XSRF-TOKEN'), false);
  assert.equal(client.cookie('XSRF-TOKEN'), undefined);
  await client.request('POST', '/api/v1/auth/logout', { csrf: 'invalid' });
  assert.equal(headers[2].get('X-XSRF-TOKEN'), 'l08-invalid-csrf');
});

test('HTTP client bounds response size and requests, with safe transport errors', async () => {
  const budget = { count: 0, maximum: 1 };
  const client = createClient({ budget, fetchImpl: async () => response() });
  await client.request('GET', '/api/v1/auth/csrf');
  await assert.rejects(client.request('GET', '/api/v1/auth/csrf'), /HTTP_BUDGET_EXCEEDED/);
  const failing = createClient({ fetchImpl: async () => { throw new Error(`sensitive ${cookie}`); } });
  await assert.rejects(failing.request('GET', '/api/v1/auth/me'), /^Error: HTTP_TRANSPORT_FAILED$/);
  const oversized = createClient({ fetchImpl: async () => response(200, 'x'.repeat(1024 * 1024)) });
  await assert.rejects(oversized.request('GET', '/api/v1/auth/me'), /HTTP_BODY_TOO_LARGE/);
  const html = createClient({ fetchImpl: async () => new Response('<html>') });
  await assert.rejects(html.request('GET', '/api/v1/auth/me'), /HTTP_BODY_NOT_JSON/);
});

test('backend listener must belong only to the process started by this run', () => {
  validateListener(123, [123]);
  for (const owners of [[], [456], [123, 456], [123, 123]]) {
    assert.throws(() => validateListener(123, owners), /BACKEND_LISTENER_NOT_OWNED/);
  }
  assert.throws(() => validateListener(undefined, []), /BACKEND_LISTENER_NOT_OWNED/);
});

test('cleared session cookies retain a private lookup handle for persisted-state evidence', async () => {
  let calls = 0;
  const client = createClient({ fetchImpl: async () => response(204, undefined, [++calls === 1
    ? `AUTHORITY_PRO_SESSION=${cookie}; Path=/; HttpOnly`
    : 'AUTHORITY_PRO_SESSION=; Max-Age=0; Path=/; HttpOnly']) });
  await client.request('POST', '/api/v1/auth/login');
  await client.request('POST', '/api/v1/auth/logout');
  assert.equal(client.cookie('AUTHORITY_PRO_SESSION'), undefined);
  assert.equal(client.lastSessionCookie(), cookie);
});

test('harness transactions commit successful work and roll back failed work', async () => {
  const commands = [];
  const connection = { query: async sql => { commands.push(sql); } };
  assert.equal(await transaction(connection, async () => 42), 42);
  assert.deepEqual(commands, ['BEGIN', 'COMMIT']);
  commands.length = 0;
  await assert.rejects(transaction(connection, async () => { throw new Error('fixture failure'); }), /fixture failure/);
  assert.deepEqual(commands, ['BEGIN', 'ROLLBACK']);
});

test('session timestamp changes are transaction-scoped to both credential and run-owned principal', async () => {
  const queries = [];
  const records = [];
  const connection = { query: async (sql, values) => { queries.push({ sql, values }); return { rowCount: 1 }; } };
  const control = sessionControls(connection, fixture, [], value => records.push(value));
  const jar = { cookie: () => cookie };
  await control.clock(jar, actor, { kind: 'absolute', offsetMs: 0 });
  assert.equal(queries[0].sql, 'BEGIN');
  assert.match(queries[1].sql, /WHERE session_id=\$4 AND principal_name=\$5/);
  assert.deepEqual(queries[1].values.slice(3), [session, actor.id]);
  assert.equal(queries[2].sql, 'COMMIT');
  assert.equal(records.length, 1);
  assert.doesNotMatch(JSON.stringify(records), new RegExp(session));
  const previous = queries.length;
  await assert.rejects(control.clock(jar, { ...actor, id: session }, { kind: 'idle', offsetMs: 0 }), /FIXTURE_OWNERSHIP_REFUSED/);
  assert.equal(queries.length, previous);
});

test('missing session fixture rolls back before recording a successful clock mutation', async () => {
  const queries = [];
  const connection = { query: async sql => { queries.push(sql); return { rowCount: 0 }; } };
  const control = sessionControls(connection, fixture, [], () => assert.fail('no evidence expected'));
  await assert.rejects(control.clock({ cookie: () => cookie }, actor, { kind: 'idle', offsetMs: 0 }), /SESSION_FIXTURE_MISSING/);
  assert.equal(queries.at(-1), 'ROLLBACK');
});

test('audit ledger view returns source counts, newest row and family A/B totals', async () => {
  const connection = { query: async sql => {
    if (/GROUP BY source_class/.test(sql)) {
      return { rows: [{ source_class: 'inventory', count: 3 }, { source_class: 'audit', count: 1 }] };
    }
    if (/ORDER BY occurred_at DESC/.test(sql)) {
      return { rows: [{ reason_code: 'authorization_denied', source_class: 'audit', correlation_id: null,
        occurred_at: new Date('2026-12-09T10:00:00Z') }] };
    }
    if (/FROM audit.control_plane_records/.test(sql)) return { rows: [{ count: 2 }] };
    if (/FROM audit.tenant_records WHERE tenant_id/.test(sql)) return { rows: [{ count: 5 }] };
    return { rows: [], rowCount: 1 };
  } };
  const control = sessionControls(connection, { owner: actor, tenantA: session }, [], () => {});
  const counts = await control.auditCounts();
  assert.deepEqual(counts.attempts, { audit: 1, inventory: 3 });
  assert.deepEqual(counts.latest, { reason: 'authorization_denied', sourceClass: 'audit', correlationId: null,
    occurredAt: '2026-12-09T10:00:00.000Z' });
  assert.equal(counts.controlPlaneRecords, 2);
  assert.equal(counts.tenantRecords, 5);
});

test('throttle reset deletes only one verified loopback row and refuses any other shape', async () => {
  const fake = rows => {
    const queries = [];
    const connection = { query: async (sql, values) => {
      queries.push(sql);
      if (/^SELECT source, failures/.test(sql)) return { rows };
      if (/^DELETE FROM identity.login_throttle WHERE source=\$1/.test(sql)) {
        assert.deepEqual(values, ['127.0.0.1']);
        return { rows: [], rowCount: rows.length === 1 ? 1 : 0 };
      }
      if (/SELECT count\(\*\)::int AS count FROM identity.login_throttle/.test(sql)) {
        return { rows: [{ count: 0 }] };
      }
      return { rows: [], rowCount: 1 };
    } };
    return sessionControls(connection, { owner: actor, tenantA: session }, [], () => {});
  };
  assert.deepEqual(await fake([{ source: '127.0.0.1', failures: 5 }]).throttleReset(),
    { source: '127.0.0.1', failures: 5, removed: 1 });
  for (const rows of [[], [{ source: '10.0.0.1', failures: 5 }],
    [{ source: '127.0.0.1', failures: 4 }], [{ source: '127.0.0.1', failures: 5 }, { source: '10.0.0.1', failures: 5 }]]) {
    await assert.rejects(fake(rows).throttleReset(), /THROTTLE_FIXTURE_MISSING/);
  }
});

test('audit fault trigger is created and dropped within the run with residue refusal', async () => {
  const queries = [];
  const records = [];
  let residue = { schemas: 0, triggers: 0 };
  const connection = { query: async (sql, values) => {
    queries.push({ sql, values });
    if (/FROM pg_namespace/.test(sql)) return { rows: [residue], rowCount: 1 };
    return { rows: [], rowCount: 1 };
  } };
  const control = sessionControls(connection, fixture, [], value => records.push(value));
  await control.auditFault('on');
  assert.ok(queries.some(({ sql }) => sql === `CREATE SCHEMA ${FAULT_SCHEMA}`));
  assert.ok(queries.some(({ sql }) => sql === `CREATE FUNCTION ${FAULT_SCHEMA}.deny_attempt_insert() RETURNS trigger `
    + "LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'L08_FAULT_AUDIT_INSERT'; END $$"));
  assert.ok(queries.some(({ sql }) => sql === `CREATE TRIGGER ${FAULT_TRIGGER} BEFORE INSERT ON audit.security_attempts `
    + `FOR EACH ROW EXECUTE FUNCTION ${FAULT_SCHEMA}.deny_attempt_insert()`));
  await control.auditFault('off');
  assert.ok(queries.some(({ sql }) => sql === `DROP TRIGGER IF EXISTS ${FAULT_TRIGGER} ON audit.security_attempts`));
  assert.ok(queries.some(({ sql }) => sql === `DROP FUNCTION IF EXISTS ${FAULT_SCHEMA}.deny_attempt_insert()`));
  assert.ok(queries.some(({ sql }) => sql === `DROP SCHEMA IF EXISTS ${FAULT_SCHEMA}`));
  assert.equal(records.filter(entry => entry.item === 8).length, 2);
  residue = { schemas: 1, triggers: 0 };
  await assert.rejects(control.auditFault('on'), /AUDIT_FAULT_RESIDUE/);
  await assert.rejects(control.auditFault('hold'), /AUDIT_FAULT_INVALID/);
  assert.ok(queries.every(({ sql }) => !/password|cookie|reference/i.test(sql)));
});

function storeConnection(options = {}) {
  const state = { granted: options.granted ?? true };
  const queries = [];
  const connection = { query: async (sql, values) => {
    queries.push({ sql, values });
    if (/^SELECT has_table_privilege/.test(sql)) return { rows: [{ granted: state.granted }] };
    if (/^REVOKE /.test(sql)) {
      if (options.revokeApplies !== false) state.granted = false;
      return { rows: [], rowCount: 1 };
    }
    if (/^GRANT /.test(sql)) {
      if (options.grantApplies !== false) state.granted = true;
      return { rows: [], rowCount: 1 };
    }
    return { rows: [], rowCount: 1 };
  } };
  return { connection, queries, state };
}

test('session privilege probes cover exactly the runtime role and both session tables', async () => {
  const { connection, queries } = storeConnection();
  const state = await sessionPrivileges(connection);
  assert.equal(state.length, SESSION_TABLES.length * SESSION_PRIVILEGES.length);
  assert.ok(state.every(entry => entry.granted));
  assert.equal(queries.length, state.length);
  for (const { sql, values } of queries) {
    assert.equal(sql, 'SELECT has_table_privilege($1,$2,$3) AS granted');
    assert.equal(values[0], SESSION_ROLE);
    assert.ok(SESSION_TABLES.includes(values[1]));
    assert.ok(SESSION_PRIVILEGES.includes(values[2]));
  }
  await assert.rejects(sessionPrivileges(connection, 'authority_pro_operator'), /STORE_FAULT_ROLE_INVALID/);
});

test('session store outage revokes and restores only the runtime session grants', async () => {
  const { connection, queries, state } = storeConnection();
  const records = [];
  const control = sessionControls(connection, fixture, [], value => records.push(value));
  await control.storeOutage();
  const revoke = queries.find(({ sql }) => /^REVOKE /.test(sql));
  assert.equal(revoke.sql, 'REVOKE SELECT, INSERT, UPDATE, DELETE ON identity.spring_session, '
    + 'identity.spring_session_attributes FROM "authority_pro_runtime"');
  assert.equal(revoke.values, undefined);
  assert.equal(state.granted, false);
  await control.storeRestore();
  const grant = queries.find(({ sql }) => /^GRANT /.test(sql));
  assert.equal(grant.sql, 'GRANT SELECT, INSERT, UPDATE, DELETE ON identity.spring_session, '
    + 'identity.spring_session_attributes TO "authority_pro_runtime"');
  assert.equal(state.granted, true);
  assert.deepEqual(records.map(entry => [entry.item, entry.name, entry.status]),
    [[3, 'fixture-store-outage-applied', 'PASS'], [3, 'fixture-store-outage-restored', 'PASS']]);
  assert.doesNotMatch(JSON.stringify(records), /password|cookie/i);
});

test('session store outage refuses residue, an ineffective revoke and an unconfirmed restore', async () => {
  const residue = storeConnection({ granted: false });
  await assert.rejects(
    sessionControls(residue.connection, fixture, [], () => assert.fail('no evidence expected')).storeOutage(),
    /STORE_FAULT_RESIDUE/);
  assert.ok(residue.queries.every(({ sql }) => !/^(REVOKE|GRANT) /.test(sql)));
  const ineffective = storeConnection({ revokeApplies: false });
  await assert.rejects(
    sessionControls(ineffective.connection, fixture, [], () => assert.fail('no evidence expected')).storeOutage(),
    /STORE_FAULT_NOT_APPLIED/);
  const unconfirmed = storeConnection({ granted: false, grantApplies: false });
  await assert.rejects(
    sessionControls(unconfirmed.connection, fixture, [], () => assert.fail('no evidence expected')).storeRestore(),
    /STORE_FAULT_RESTORE_FAILED/);
});

test('retention eligibility counts and deleted rows are validated strictly', () => {
  const counts = { tenant_records: 1, control_plane_records: 1, security_attempts: 1 };
  validateRetentionCounts(counts, counts, 'RETENTION_COUNTS_INVALID');
  assert.throws(() => validateRetentionCounts({ ...counts, control_plane_records: 0 }, counts, 'RETENTION_COUNTS_INVALID'),
    /RETENTION_COUNTS_INVALID/);
  assert.deepEqual(retentionDeleted([{ table_name: 'tenant_records', removed: 1 },
    { table_name: 'control_plane_records', removed: 2 }, { table_name: 'security_attempts', removed: 3 }]),
    { tenant_records: 1, control_plane_records: 2, security_attempts: 3 });
  assert.throws(() => retentionDeleted([{ table_name: 'tenant_records', removed: 1 }]), /RETENTION_RESULT_INVALID/);
});

test('retention controls run the canonical purge/proof SQL and parse its counts', async () => {
  const queries = [];
  const runId = '00000000-0000-4000-8000-000000000777';
  const connection = { query: async (sql, values) => {
    queries.push({ sql, values });
    if (/^SELECT \(SELECT count/.test(sql)) {
      return { rows: [{ control_plane_records: 0, security_attempts: 0 }] };
    }
    if (/FROM audit\.tenant_records WHERE tenant_id=\$1 AND occurred_at/.test(sql)) return { rows: [{ tenant_records: 0 }] };
    if (/^BEGIN;/.test(sql) && /audit\.retention\.executed/.test(sql)) {
      return [{ rows: [] }, { rows: [{ table_name: 'tenant_records', removed: 1 },
        { table_name: 'control_plane_records', removed: 1 }, { table_name: 'security_attempts', removed: 1 }] }];
    }
    return { rows: [], rowCount: 1 };
  } };
  const control = retentionControls(connection, { owner: actor, tenantA: session }, [], () => {});
  assert.deepEqual(await control.eligible(), { tenant_records: 0, control_plane_records: 0, security_attempts: 0 });
  const outcome = await control.execute(runId);
  assert.deepEqual(outcome.deleted, { tenant_records: 1, control_plane_records: 1, security_attempts: 1 });
  const purge = queries.find(({ sql }) => /^BEGIN;/.test(sql) && /audit\.retention\.executed/.test(sql));
  assert.ok(purge && purge.sql.includes(runId) && purge.sql.includes('COMMIT;'));
  assert.ok(purge.sql.includes(`SET LOCAL app.tenant_id = '${session}'`));
});

test('a commit fault trigger is deferred and dropped with residue refusal', async () => {
  const queries = [];
  const records = [];
  let residue = { schemas: 0, triggers: 0 };
  const connection = { query: async (sql, values) => {
    queries.push({ sql, values });
    if (/FROM pg_namespace/.test(sql)) return { rows: [residue], rowCount: 1 };
    return { rows: [], rowCount: 1 };
  } };
  const control = retentionControls(connection, { owner: actor, tenantA: session }, [], value => records.push(value));
  await control.commitFault('on');
  assert.ok(queries.some(({ sql }) => sql === `CREATE SCHEMA ${COMMIT_FAULT_SCHEMA}`));
  assert.ok(queries.some(({ sql }) => sql === `CREATE CONSTRAINT TRIGGER ${COMMIT_FAULT_TRIGGER} `
    + `AFTER INSERT ON audit.control_plane_records DEFERRABLE INITIALLY DEFERRED FOR EACH ROW `
    + `EXECUTE FUNCTION ${COMMIT_FAULT_SCHEMA}.deny_commit()`));
  await control.commitFault('off');
  assert.ok(queries.some(({ sql }) => sql === `DROP TRIGGER IF EXISTS ${COMMIT_FAULT_TRIGGER} ON audit.control_plane_records`));
  assert.equal(records.filter(entry => entry.item === 10).length, 2);
  residue = { schemas: 0, triggers: 1 };
  await assert.rejects(control.commitFault('on'), /AUDIT_FAULT_RESIDUE/);
  await assert.rejects(control.commitFault('hold'), /COMMIT_FAULT_INVALID/);
});

test('the store-outage probe only waits for the process to leave', async () => {
  const exited = await waitExit({ exitCode: 1, signalCode: null }, 1000, new AbortController().signal);
  assert.deepEqual(exited, { exited: true, exitCode: 1, signalCode: null });
  const alive = await waitExit({ exitCode: null, signalCode: null }, 60, new AbortController().signal);
  assert.deepEqual(alive, { exited: false, exitCode: null, signalCode: null });
  const controller = new AbortController();
  controller.abort();
  await assert.rejects(waitExit({ exitCode: null, signalCode: null }, 1000, controller.signal), /RUN_INTERRUPTED/);
});

test('boot refusal probes cover the settings guard without a main connection', () => {
  assert.equal(BOOT_REFUSALS.length, 5);
  assert.equal(new Set(BOOT_REFUSALS.map(variant => variant.name)).size, 5);
  for (const variant of BOOT_REFUSALS) {
    assert.match(variant.token, /^[A-Z][A-Z0-9_]+$/);
    assert.ok(!variant.environment?.AUTHORITY_PRO_DATABASE
      || variant.name === 'boot-main-database-selection-refused');
  }
  const byName = Object.fromEntries(BOOT_REFUSALS.map(variant => [variant.name, variant]));
  assert.equal(byName['boot-env-override-refused'].environment.SPRING_PROFILES_ACTIVE.length > 0, true);
  assert.deepEqual(byName['boot-command-line-refused'].args, ['--server.port=8081']);
  assert.equal(byName['boot-mode-invalid-refused'].environment.AUTHORITY_PRO_MODE, 'l08-invalid');
  assert.deepEqual(byName['boot-mode-without-database-refused'].removeKeys, ['AUTHORITY_PRO_DATABASE']);
  assert.equal(byName['boot-main-database-selection-refused'].environment.AUTHORITY_PRO_DATABASE, 'authority_pro');
  assert.notEqual(byName['boot-main-database-selection-refused'].environment.AUTHORITY_PRO_DATABASE, DATABASE);
});

test('matrix options keep retention controls under one key, never at top level', () => {
  const owner = { query: async () => ({ rows: [], rowCount: 0 }) };
  const retentionNames = ['eligible', 'seed', 'state', 'clear', 'commitFault', 'execute'];
  const options = matrixOptions({ owner, fixtures: { owner: actor, tenantA: session }, password: 'l08-test-password',
    secrets: [], record: () => {}, client: () => 'client' });
  assert.equal(options.fixtures.password, 'l08-test-password');
  assert.equal(options.client(), 'client');
  for (const name of retentionNames) assert.equal(typeof options.retention?.[name], 'function', name);
  for (const name of retentionNames) assert.equal(options[name], undefined, name);
  for (const name of ['clock', 'throttle', 'persisted', 'mutate', 'auditCounts', 'auditFault']) {
    assert.equal(typeof options[name], 'function', name);
  }
  assert.equal(typeof options.record, 'function');
});

test('fixture seed failure is rolled back and never provisions or migrates another database', async () => {
  const queries = [];
  const connection = { query: async sql => { queries.push(sql); return { rows: [], rowCount: 0 }; } };
  await assert.rejects(seedFixtures(connection, fixture), /OPERATOR_MISSING/);
  assert.equal(queries[0], 'BEGIN');
  assert.equal(queries.at(-1), 'ROLLBACK');
  assert.ok(queries.every(sql => !/CREATE|DROP|TRUNCATE|DELETE|GRANT/.test(sql)));
});

test('fixture retirement only disables known accounts and expires their session rows', async () => {
  const names = ['owner', 'auditor', 'admin', 'noGrant', 'disabled', 'disabledMembership', 'staleRole'];
  const actors = Object.fromEntries(names.map((name, index) => [name, { id: `00000000-0000-4000-8000-${String(index + 1).padStart(12, '0')}` }]));
  const queries = [];
  const connection = { query: async (sql, values) => { queries.push({ sql, values }); return { rowCount: 7 }; } };
  const result = await retireFixtures(connection, actors);
  assert.equal(result.fixturesRetained, true);
  assert.equal(result.databaseRetained, true);
  assert.equal(queries[0].sql, 'BEGIN');
  assert.match(queries[1].sql, /WHERE user_id=ANY\(\$1::uuid\[\]\)/);
  assert.match(queries[2].sql, /WHERE principal_name=ANY\(\$1::text\[\]\)/);
  assert.deepEqual(queries[1].values[0], names.map(name => actors[name].id));
  assert.equal(queries.at(-1).sql, 'COMMIT');
  assert.ok(queries.every(({ sql }) => !/DELETE|DROP|TRUNCATE/.test(sql)));
});

test('partial HTTP evidence never becomes full-item PASS and a failure stays FAIL', () => {
  const items = summarizeItems([{ item: 3, status: 'PASS' }, { item: 3, status: 'FAIL' }, { item: 7, status: 'PASS' }]);
  assert.equal(Object.keys(items).length, 14);
  assert.equal(items[3].status, 'FAIL');
  assert.equal(items[7].status, 'NOT RUN');
  assert.equal(items[7].passedChecks, 1);
  assert.equal(items[11].status, 'ABSENT');
  assert.equal(items[14].status, 'NOT RUN');
});

test('catalogue fault variants mutate the packaged descriptor distinctly', () => {
  const descriptor = readFileSync(
    new URL('../backend/src/main/resources/authority-pro/modules/identity.json', import.meta.url), 'utf8');
  const [malformed, missing, incompatible] = CATALOGUE_FAULTS.map(fault => mutateCatalogueDescriptor(descriptor, fault));
  assert.throws(() => JSON.parse(malformed.toString('utf8')));
  assert.ok(!missing.toString('utf8').includes('"trust"'));
  assert.equal(JSON.parse(missing.toString('utf8')).id, 'identity');
  assert.equal(JSON.parse(incompatible.toString('utf8')).kind, 'business-module');
  assert.deepEqual(CATALOGUE_FAULTS.map(fault => fault.code), ['MALFORMED_JSON', 'FIELD_MISSING', 'CONSTANT_INVALID']);
  for (const fault of CATALOGUE_FAULTS) {
    assert.equal(catalogueFaultEntry(fault), 'BOOT-INF/classes/authority-pro/modules/identity.json');
  }
  assert.throws(() => mutateCatalogueDescriptor('{}', { ...CATALOGUE_FAULTS[1], apply: text => text }),
    /CATALOGUE_FAULT_MUTATION_INVALID/);
});

test('catalogue fault verdict refuses any fabricated module, leaked detail or anonymous read', () => {
  const ok = { booted: true, inventoryStatus: 503, inventoryCode: 'INVENTORY_UNAVAILABLE',
    inventoryDetail: 'The module catalogue is unavailable.', modulesExposed: false, validationCodeExposed: false,
    anonymousStatus: 401, anonymousCode: 'AUTHENTICATION_REQUIRED' };
  assert.equal(catalogueFaultVerdict(ok), true);
  for (const degraded of [{ booted: false }, { inventoryStatus: 200 }, { inventoryStatus: 403 },
    { inventoryCode: 'AUTHORIZATION_DENIED' }, { inventoryDetail: 'The authorization service is unavailable.' },
    { modulesExposed: true }, { validationCodeExposed: true }, { anonymousStatus: 200 },
    { anonymousCode: 'SESSION_EXPIRED' }]) {
    assert.equal(catalogueFaultVerdict({ ...ok, ...degraded }), false, JSON.stringify(degraded));
  }
});

test('catalogue recovery demands the pre-fault payload hash', () => {
  const baseline = 'c'.repeat(64);
  assert.equal(payloadRecoveryVerdict({ httpStatus: 200, payloadSha256: baseline, baselineSha256: baseline }), true);
  assert.equal(payloadRecoveryVerdict({ httpStatus: 200, payloadSha256: 'd'.repeat(64), baselineSha256: baseline }), false);
  assert.equal(payloadRecoveryVerdict({ httpStatus: 503, payloadSha256: baseline, baselineSha256: baseline }), false);
  assert.equal(payloadRecoveryVerdict({ httpStatus: 200, payloadSha256: null, baselineSha256: baseline }), false);
});

test('timeout fault locks exactly the grant catalogue and demands the bounded envelope', () => {
  assert.equal(TIMEOUT_LOCK_SQL, 'LOCK TABLE access.role_permissions IN ACCESS EXCLUSIVE MODE');
  const ok = { httpStatus: 503, code: 'INVENTORY_UNAVAILABLE', type: 'urn:authority-pro:problem:inventory-unavailable',
    detail: 'The authorization service is unavailable.', elapsedMs: 5200, leaked: false };
  assert.equal(timeoutFaultVerdict(ok), true);
  assert.equal(timeoutFaultVerdict({ ...ok, elapsedMs: 3000 }), true);
  for (const degraded of [{ httpStatus: 200 }, { httpStatus: 403 }, { code: 'AUDIT_UNAVAILABLE' },
    { type: 'urn:authority-pro:problem:catalogue-unavailable' }, { detail: 'The module catalogue is unavailable.' },
    { elapsedMs: 2999 }, { leaked: true }]) {
    assert.equal(timeoutFaultVerdict({ ...ok, ...degraded }), false, JSON.stringify(degraded));
  }
});
