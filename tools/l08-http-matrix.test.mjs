import assert from 'node:assert/strict';
import { createHash, randomUUID } from 'node:crypto';
import { test } from 'node:test';
import {
  ROUTES, envelopeProblems, echoes, expiryCases, expiredAtBoundary, inspectInventory, problemType,
  runHttpMatrix, scopeHeaders,
} from './l08-http-matrix.mjs';
import { validateEvidence } from './l08-http.mjs';

const uuid = value => `00000000-0000-4000-8000-${String(value).padStart(12, '0')}`;
const fixtures = {
  owner: { id: uuid(1), login: 'l08-unit-0' },
  auditor: { id: uuid(2), login: 'l08-unit-1' },
  admin: { id: uuid(3), login: 'l08-unit-2' },
  noGrant: { id: uuid(4), login: 'l08-unit-3' },
  disabled: { id: uuid(5), login: 'l08-unit-4' },
  disabledMembership: { id: uuid(6), login: 'l08-unit-5' },
  staleRole: { id: uuid(7), login: 'l08-unit-6' },
  tenantA: uuid(101),
  tenantB: uuid(102),
  companyA: uuid(103),
  companyA2: uuid(104),
  companyB: uuid(105),
  companyB2: uuid(106),
  siteA: uuid(107),
  password: 'unit-password-value-do-not-record',
};

const permissionsByRole = {
  TENANT_OWNER: ['access.membership.manage', 'audit.read.control_plane', 'audit.read.tenant',
    'platform.inventory.read', 'security.attempts.read', 'tenancy.settings.manage'],
  TENANT_ADMIN: ['access.membership.manage', 'tenancy.settings.manage'],
  TENANT_AUDITOR: ['audit.read.control_plane', 'audit.read.tenant', 'security.attempts.read'],
};

const tenants = { [fixtures.tenantA]: { name: 'L08 tenant A', companies: [fixtures.companyA, fixtures.companyA2] },
  [fixtures.tenantB]: { name: 'L08 tenant B', companies: [fixtures.companyB, fixtures.companyB2] } };
const companyNames = { [fixtures.companyA]: 'L08 company A', [fixtures.companyA2]: 'L08 company A',
  [fixtures.companyB]: 'L08 company B', [fixtures.companyB2]: 'L08 company B' };

const STATUS_TITLES = { 400: 'Bad Request', 401: 'Unauthorized', 403: 'Forbidden', 404: 'Not Found',
  405: 'Method Not Allowed', 409: 'Conflict', 429: 'Too Many Requests', 503: 'Service Unavailable' };
const PROBLEM_DETAILS = {
  AUTHENTICATION_REQUIRED: 'Authentication is required.',
  AUTHENTICATION_THROTTLED: 'Too many authentication attempts.',
  SESSION_EXPIRED: 'The session is no longer valid.',
  AUTHORIZATION_DENIED: 'The request is not permitted.',
  SCOPE_INVALID: 'The selected scope is invalid.',
  AUDIT_QUERY_INVALID: 'The audit query is invalid.',
  AUDIT_UNAVAILABLE: 'The audit service is unavailable.',
  INVENTORY_UNAVAILABLE: 'The module catalogue is unavailable.',
  VALIDATION_FAILED: 'The request did not pass validation.',
  BAD_REQUEST: 'The request could not be accepted.',
  REQUEST_REJECTED: 'The request could not be completed.',
  CSRF_REJECTED: 'The request could not be verified.',
  SESSION_CURRENT: 'The session is the current session.',
  SESSION_NOT_FOUND: 'The session was not found.',
  SESSION_STORE_UNAVAILABLE: 'The session service is unavailable.',
};

function problem(status, code) {
  const occurrence = randomUUID();
  return { status, body: { code, type: problemType(code),
    title: STATUS_TITLES[status] ?? 'Request failed',
    detail: PROBLEM_DETAILS[code] ?? 'The request could not be completed.',
    instance: `urn:uuid:${occurrence}`, traceId: occurrence.replaceAll('-', '') }, cookies: [] };
}

function inventoryPayload() {
  const module = (id, permissions, owned) => ({
    id, version: '0.1.0', digest: `sha256:${createHash('sha256').update(id).digest('hex')}`,
    lifecycle: 'REGISTERED', availabilityReason: 'COMPILED_FIRST_PARTY', dependencies: [],
    capabilities: { provides: [], requires: [] },
    permissions: permissions.map(code => ({ id: code, scope: 'tenant' })),
    dataOwnership: Array.from({ length: owned }, (unused, index) => ({ name: `resource-${index}`, scope: 'tenant' })),
  });
  return { buildRevision: 'unit-build-revision', modules: [
    module('access', ['audit.read.tenant', 'audit.read.control_plane', 'security.attempts.read',
      'tenancy.settings.manage', 'access.membership.manage', 'platform.inventory.read'], 3),
    module('audit', [], 3),
    module('identity', [], 6),
    module('runtime', [], 0),
    module('tenancy', [], 4),
  ] };
}

function simulation(overrides = {}) {
  const state = {
    serial: 1, sessions: [], throttle: new Map(), references: new Set(), restores: 0,
    accounts: new Map(),
    memberships: new Map(),
    grants: new Map(),
    attempts: [],
    fault: false,
    storeOutage: false,
    retention: { seeded: null, fault: false, purged: false, proof: null },
  };
  for (const actor of [fixtures.owner, fixtures.auditor, fixtures.admin, fixtures.noGrant,
    fixtures.disabled, fixtures.disabledMembership, fixtures.staleRole]) {
    state.accounts.set(actor.id, actor.id === fixtures.disabled.id ? 'disabled' : 'active');
    state.memberships.set(actor.id, new Map([[fixtures.tenantA, { active: actor.id !== fixtures.disabledMembership.id, revision: 1 }]]));
    state.grants.set(actor.id, []);
  }
  state.memberships.get(fixtures.owner.id).set(fixtures.tenantB, { active: true, revision: 1 });
  state.grants.set(fixtures.owner.id, [
    { tenant: fixtures.tenantA, company: fixtures.companyA, role: 'TENANT_OWNER', revision: 1 },
    { tenant: fixtures.tenantB, company: fixtures.companyB, role: 'TENANT_OWNER', revision: 1 },
  ]);
  state.grants.set(fixtures.auditor.id, [{ tenant: fixtures.tenantA, company: null, role: 'TENANT_AUDITOR', revision: 1 }]);
  state.grants.set(fixtures.admin.id, [{ tenant: fixtures.tenantA, company: fixtures.companyA, role: 'TENANT_ADMIN', revision: 1 }]);
  state.grants.set(fixtures.disabledMembership.id,
    [{ tenant: fixtures.tenantA, company: fixtures.companyA, role: 'TENANT_OWNER', revision: 1 }]);
  state.grants.set(fixtures.staleRole.id,
    [{ tenant: fixtures.tenantA, company: fixtures.companyA, role: 'TENANT_OWNER', revision: 2 }]);

  const reference = session => {
    const value = createHash('sha256').update(session.id).digest('hex');
    state.references.add(value);
    return value;
  };
  const liveSessions = userId => state.sessions.filter(session => session.userId === userId && session.live);
  const cap = userId => {
    const live = liveSessions(userId);
    while (live.length > 3) live.shift().live = false;
  };
  const actorOf = jar => (jar.actor && state.accounts.has(jar.actor.id) && jar.session?.live ? jar.actor : null);
  const presented = jar => Boolean(jar.session);
  const unauthorized = jar => problem(401, presented(jar) ? 'SESSION_EXPIRED' : 'AUTHENTICATION_REQUIRED');
  // Deny-by-default admission: a refusal is recorded in family C in the same decision, and any
  // insert failure surfaces as a 503 instead of a fabricated decision.
  const deny = source => {
    if (state.fault) return problem(503, source === 'audit' ? 'AUDIT_UNAVAILABLE' : 'INVENTORY_UNAVAILABLE');
    state.attempts.push({ reason: 'authorization_denied', sourceClass: source, correlationId: null,
      occurredAt: new Date().toISOString() });
    return problem(403, 'AUTHORIZATION_DENIED');
  };

  const rolesFor = (actor, headers) => {
    const tenant = headers['X-Authority-Tenant'];
    if (!tenant || !tenants[tenant]) return { error: problem(400, 'SCOPE_INVALID') };
    const company = headers['X-Authority-Company'];
    if (company && !companyNames[company]) return { error: problem(400, 'SCOPE_INVALID') };
    const membership = state.memberships.get(actor.id)?.get(tenant);
    if (!membership || !membership.active) return { denied: true };
    if (company && !tenants[tenant].companies.includes(company)) return { denied: true };
    const roles = [...new Set((state.grants.get(actor.id) ?? [])
      .filter(grant => grant.tenant === tenant && grant.revision === membership.revision
        && (grant.company === null || grant.company === company))
      .map(grant => grant.role))];
    return { tenant, company: company ?? null, membership, roles };
  };

  function respond(world, jar, method, path, options = {}) {
    const [pathname, queryString] = path.split('?');
    const headers = options.headers ?? {};
    const csrf = options.csrf ?? 'valid';
    const unsafe = !['GET', 'HEAD', 'OPTIONS'].includes(method);
    if (path.startsWith('/api/v1/auth/') && unsafe && csrf !== 'valid') return problem(403, 'CSRF_REJECTED');
    // A session-table outage fails every session lookup and every session write; the leak
    // override models a product that answers normally instead of failing closed.
    if (state.storeOutage && (jar.session || (path === '/api/v1/auth/login' && method === 'POST'))) {
      const bypass = overrides.storeOutageLeak === 'me' && path === '/api/v1/auth/me';
      if (!bypass) return problem(503, 'SESSION_STORE_UNAVAILABLE');
    }
    if (overrides.leakAnonymousMe && path === '/api/v1/auth/me') {
      return { status: 200, body: { userId: fixtures.owner.id, login: fixtures.owner.login, memberships: [{}, {}] }, cookies: [] };
    }
    if (path === '/actuator/health/liveness') return { status: 200, body: { status: 'UP' }, cookies: [] };
    if (path === '/actuator/health/readiness') {
      return overrides.readiness ?? { status: 503, body: { status: 'OUT_OF_SERVICE' }, cookies: [] };
    }
    if (path === '/api/v1/auth/csrf' && method === 'GET') {
      return { status: 204, body: null, cookies: [{ name: 'XSRF-TOKEN', httpOnly: false, secure: false, sameSite: 'Lax', path: '/' }] };
    }
    if (path === '/api/v1/auth/login' && method === 'POST') {
      const body = options.body;
      if (typeof body !== 'object' || body === null || Array.isArray(body)) return problem(400, 'BAD_REQUEST');
      if (typeof body.login !== 'string' || body.login.trim().length === 0 || body.login.length > 200
        || typeof body.password !== 'string' || body.password.length === 0 || body.password.length > 256) {
        return problem(400, 'VALIDATION_FAILED');
      }
      const throttleApplies = !overrides.blockedIgnoresThrottle
        && !(overrides.spoofBypass && headers['X-Forwarded-For']);
      if (throttleApplies && (state.throttle.get('127.0.0.1') ?? 0) >= 5) {
        return problem(429, 'AUTHENTICATION_THROTTLED');
      }
      const actor = [fixtures.owner, fixtures.auditor, fixtures.admin, fixtures.noGrant,
        fixtures.disabled, fixtures.disabledMembership, fixtures.staleRole].find(candidate => candidate.login === body.login);
      if (!actor || actor.id === fixtures.disabled.id || body.password !== fixtures.password) {
        state.throttle.set('127.0.0.1', (state.throttle.get('127.0.0.1') ?? 0) + 1);
        return problem(401, 'AUTHENTICATION_REQUIRED');
      }
      state.throttle.clear();
      jar.actor = actor;
      jar.session = { id: `s${state.serial++}`, userId: actor.id, live: true, expired: false };
      jar.issued = `issued-${jar.session.id}`;
      state.sessions.push(jar.session);
      cap(actor.id);
      return { status: 204, body: null,
        cookies: [{ name: 'AUTHORITY_PRO_SESSION', httpOnly: true, secure: false, sameSite: 'Lax', path: '/' }] };
    }
    if (path === '/api/v1/auth/me') {
      const actor = actorOf(jar);
      if (!actor) return unauthorized(jar);
      if (method !== 'GET') return problem(405, 'REQUEST_REJECTED');
      if (state.accounts.get(actor.id) === 'disabled') {
        jar.session.live = false;
        return problem(401, 'SESSION_EXPIRED');
      }
      const memberships = [...state.memberships.get(actor.id).entries()].filter(([, value]) => value.active);
      return { status: 200, body: { userId: actor.id, login: actor.login, displayName: 'L08 unit',
        memberships: memberships.map(() => ({})) }, cookies: [] };
    }
    if (path === '/api/v1/auth/sessions') {
      const actor = actorOf(jar);
      if (!actor) return unauthorized(jar);
      if (method !== 'GET') return problem(405, 'REQUEST_REJECTED');
      const list = liveSessions(actor.id).toReversed().map(session => ({
        reference: reference(session), created: '2026-12-08T10:00:00Z', lastAccessed: '2026-12-08T10:00:00Z',
        current: session === jar.session,
      }));
      return { status: 200, body: { sessions: list }, cookies: [] };
    }
    if (path === '/api/v1/auth/logout') {
      const actor = actorOf(jar);
      if (!actor) return unauthorized(jar);
      if (method !== 'POST') return problem(405, 'REQUEST_REJECTED');
      jar.session.live = false;
      jar.session = null;
      return { status: 204, body: null, cookies: [] };
    }
    if (path === '/api/v1/auth/sessions/revoke-others' && method === 'POST') {
      const actor = actorOf(jar);
      if (!actor) return unauthorized(jar);
      const others = liveSessions(actor.id).filter(session => session !== jar.session);
      for (const session of others) session.live = false;
      return { status: 200, body: { revoked: others.length }, cookies: [] };
    }
    if (path === '/api/v1/auth/sessions/revoke' && method === 'POST') {
      const actor = actorOf(jar);
      if (!actor) return unauthorized(jar);
      const body = options.body;
      if (typeof body !== 'object' || body === null || Array.isArray(body)) return problem(400, 'BAD_REQUEST');
      const wanted = body.reference;
      if (typeof wanted !== 'string' || wanted.length < 1 || wanted.length > 128) return problem(400, 'VALIDATION_FAILED');
      for (const session of liveSessions(actor.id)) {
        if (reference(session) !== wanted) continue;
        if (session === jar.session) return problem(409, 'SESSION_CURRENT');
        session.live = false;
        return { status: 200, body: { revoked: 1 }, cookies: [] };
      }
      return problem(404, 'SESSION_NOT_FOUND');
    }
    if (path === '/api/v1/auth/sessions/revoke') return problem(405, 'REQUEST_REJECTED');
    if (path.startsWith('/api/v1/auth/')) {
      const actor = actorOf(jar);
      if (!actor) return unauthorized(jar);
      return problem(404, 'REQUEST_REJECTED');
    }
    if (path === '/api/v1/access/bootstrap') {
      const actor = actorOf(jar);
      if (!actor) return unauthorized(jar);
      if (method !== 'GET') return problem(403, 'AUTHORIZATION_DENIED');
      if (state.accounts.get(actor.id) !== 'active') return problem(403, 'AUTHORIZATION_DENIED');
      if (headers['X-Authority-Site']) return problem(400, 'SCOPE_INVALID');
      const scope = rolesFor(actor, headers);
      if (scope.error) return scope.error;
      const authorized = !scope.denied && scope.roles.length > 0;
      if (overrides.leakTenantOnlyScope && !authorized && !headers['X-Authority-Company']) {
        return { status: 200, body: { tenantId: headers['X-Authority-Tenant'], tenantName: 'L08 tenant A',
          companyId: null, companyName: null, authorizationRevision: 1, roles: ['TENANT_OWNER'],
          permissions: permissionsByRole.TENANT_OWNER }, cookies: [] };
      }
      if (!authorized) return problem(403, 'AUTHORIZATION_DENIED');
      const permissions = [...new Set(scope.roles.flatMap(role => permissionsByRole[role]))].sort();
      return { status: 200, body: { tenantId: scope.tenant, tenantName: tenants[scope.tenant].name,
        companyId: scope.company, companyName: scope.company ? companyNames[scope.company] : null,
        authorizationRevision: scope.membership.revision, roles: [...scope.roles].sort(), permissions }, cookies: [] };
    }
    if (path === '/api/v1/platform/inventory') {
      const actor = actorOf(jar);
      if (!actor) return unauthorized(jar);
      if (method !== 'GET') return problem(403, 'AUTHORIZATION_DENIED');
      if (state.accounts.get(actor.id) === 'disabled') return deny('inventory');
      const grants = state.grants.get(actor.id) ?? [];
      if (!grants.some(grant => permissionsByRole[grant.role].includes('platform.inventory.read'))) {
        return deny('inventory');
      }
      return { status: 200, body: overrides.inventoryPayload ?? inventoryPayload(), cookies: [] };
    }
    if (pathname === '/api/v1/audit/tenant-records') {
      const actor = actorOf(jar);
      if (!actor) return unauthorized(jar);
      if (method !== 'GET') return problem(403, 'AUTHORIZATION_DENIED');
      if (state.accounts.get(actor.id) !== 'active') return deny('audit');
      if (headers['X-Authority-Site']) return problem(400, 'SCOPE_INVALID');
      const tenant = headers['X-Authority-Tenant'];
      const wellFormed = value => typeof value === 'string'
        && /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(value);
      if (!wellFormed(tenant)) return problem(400, 'SCOPE_INVALID');
      const companyHeader = headers['X-Authority-Company'];
      if (companyHeader && !wellFormed(companyHeader)) return problem(400, 'SCOPE_INVALID');
      const membership = state.memberships.get(actor.id)?.get(tenant);
      if (!membership?.active) return deny('audit');
      if (companyHeader && !tenants[tenant]?.companies.includes(companyHeader)) return deny('audit');
      const roles = [...new Set((state.grants.get(actor.id) ?? [])
        .filter(grant => grant.tenant === tenant && grant.revision === membership.revision
          && (grant.company === null || grant.company === companyHeader))
        .map(grant => grant.role))];
      if (!roles.some(role => permissionsByRole[role].includes('audit.read.tenant'))) return deny('audit');
      const params = new URLSearchParams(queryString ?? '');
      if (params.has('limit')) {
        const limit = params.get('limit');
        if (!/^\d+$/.test(limit) || Number(limit) < 1 || Number(limit) > 100) return problem(400, 'AUDIT_QUERY_INVALID');
      }
      if (params.has('action') && params.get('action') !== 'audit.retention.executed'
        && params.get('action') !== 'audit.integrity.anchored') return problem(400, 'AUDIT_QUERY_INVALID');
      if (params.has('from')
        && !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,9})?Z$/.test(params.get('from'))) {
        return problem(400, 'AUDIT_QUERY_INVALID');
      }
      if (params.has('actorId') && !/^[0-9a-f-]{36}$/.test(params.get('actorId'))) return problem(400, 'AUDIT_QUERY_INVALID');
      if (params.has('targetType') && !params.has('targetId')) return problem(400, 'AUDIT_QUERY_INVALID');
      if (params.has('beforeOccurredAt') && !params.has('beforeRecordId')) return problem(400, 'AUDIT_QUERY_INVALID');
      return { status: 200, body: { items: [], nextOccurredAt: null, nextRecordId: null }, cookies: [] };
    }
    throw new Error(`SIMULATION_UNHANDLED ${method} ${path}`);
  }

  const sessionExpired = (jar, value) => {
    if (!jar.session) return;
    jar.session.expired = value;
    if (value) jar.session.live = false;
  };

  const restoreFor = kind => async () => {
    if (kind === 'role') {
      state.grants.get(fixtures.owner.id)[0].role = 'TENANT_OWNER';
    } else if (kind === 'membership') {
      state.memberships.get(fixtures.admin.id).get(fixtures.tenantA).active = true;
    } else if (kind === 'disabled') {
      state.accounts.set(fixtures.owner.id, 'active');
    }
    state.restores++;
  };

  return {
    state,
    fixtures,
    client: () => {
      const jar = { actor: null, session: null, issued: null };
      jar.request = (method, path, options) => Promise.resolve(respond(state, jar, method, path, options));
      jar.cookie = () => undefined;
      jar.lastSessionCookie = () => jar.issued;
      return jar;
    },
    clock: async (jar, actor, testCase) => {
      if (actor.id !== jar.actor?.id) throw new Error('FIXTURE_OWNERSHIP_REFUSED');
      sessionExpired(jar, expiredAtBoundary(testCase));
      return { referenceTime: 0 };
    },
    persisted: async jar => ({ present: Boolean(jar.session?.live && !jar.session?.expired),
      live: Boolean(jar.session?.live && !jar.session?.expired) }),
    mutate: async (actor, kind) => {
      if (kind === 'role') state.grants.get(actor.id)[0].role = 'TENANT_ADMIN';
      if (kind === 'membership') state.memberships.get(actor.id).get(fixtures.tenantA).active = false;
      if (kind === 'disabled') state.accounts.set(actor.id, 'disabled');
      return restoreFor(kind);
    },
    throttle: async () => [...state.throttle.entries()].map(([source, failures]) => ({ source, failures })),
    throttleReset: async () => {
      const entries = [...state.throttle.entries()];
      if (entries.length !== 1 || entries[0][0] !== '127.0.0.1' || entries[0][1] < 5) {
        throw new Error('THROTTLE_FIXTURE_MISSING');
      }
      state.throttle.clear();
      return { source: '127.0.0.1', failures: entries[0][1], removed: 1 };
    },
    storeOutage: async () => {
      if (state.storeOutage) throw new Error('STORE_FAULT_RESIDUE');
      state.storeOutage = true;
    },
    storeRestore: async () => {
      if (!state.storeOutage) throw new Error('STORE_FAULT_NOT_APPLIED');
      state.storeOutage = false;
    },
    auditCounts: async () => {
      const sources = [...new Set(state.attempts.map(attempt => attempt.sourceClass))].sort();
      return { attempts: Object.fromEntries(sources.map(source => [source,
        state.attempts.filter(attempt => attempt.sourceClass === source).length])),
        latest: state.attempts.at(-1) ?? null,
        tenantRecords: 0,
        controlPlaneRecords: 0 };
    },
    auditFault: async kind => {
      if (!['on', 'off'].includes(kind)) throw new Error('AUDIT_FAULT_INVALID');
      if (kind === 'on' && state.fault) throw new Error('AUDIT_FAULT_RESIDUE');
      if (kind === 'off' && !state.fault) throw new Error('AUDIT_FAULT_CLEANUP_FAILED');
      state.fault = kind === 'on';
    },
    retention: {
      eligible: async () => {
        const seeded = Boolean(state.retention.seeded) && !state.retention.purged;
        return { tenant_records: seeded ? 1 : 0, control_plane_records: seeded ? 1 : 0, security_attempts: seeded ? 1 : 0 };
      },
      seed: async () => {
        if (state.retention.seeded) throw new Error('RETENTION_FIXTURE_SEED_FAILED');
        state.retention.seeded = { tenant: uuid(201), control: uuid(202), attempt: uuid(203) };
        return state.retention.seeded;
      },
      state: async (ids, runId) => {
        const present = Boolean(state.retention.seeded) && !state.retention.purged;
        const proof = state.retention.proof === runId;
        return { controlPresent: present ? 1 : 0, attemptPresent: present ? 1 : 0, tenantPresent: present ? 1 : 0,
          proofPresent: proof, proofMetadata: proof ? { removedCount: 3 } : null };
      },
      clear: async () => {
        const present = Boolean(state.retention.seeded) && !state.retention.purged;
        state.retention.seeded = null;
        return { tenant_records: present ? 1 : 0, control_plane_records: present ? 1 : 0, security_attempts: present ? 1 : 0 };
      },
      commitFault: async kind => {
        if (!['on', 'off'].includes(kind)) throw new Error('COMMIT_FAULT_INVALID');
        if (kind === 'on' && state.retention.fault) throw new Error('AUDIT_FAULT_RESIDUE');
        if (kind === 'off' && !state.retention.fault) throw new Error('COMMIT_FAULT_CLEANUP_FAILED');
        state.retention.fault = kind === 'on';
      },
      execute: async runId => {
        if (state.retention.fault) throw new Error('L08_FAULT_COMMIT');
        state.retention.purged = true;
        state.retention.proof = runId;
        return { deleted: { tenant_records: 1, control_plane_records: 1, security_attempts: 1 } };
      },
    },
  };
}

function collector(records) {
  return entry => {
    records.push(entry);
    if (entry.status === 'FAIL') throw new Error('CHECK_FAILED');
  };
}

test('the eight session routes and six expiry cases are fixed', () => {
  assert.equal(ROUTES.length, 8);
  assert.deepEqual(ROUTES.map(route => route.name), ['auth-logout', 'auth-me', 'auth-sessions', 'auth-revoke',
    'auth-revoke-others', 'access-bootstrap', 'platform-inventory', 'audit-tenant-records']);
  assert.deepEqual(ROUTES.map(route => route.method), ['POST', 'GET', 'GET', 'POST', 'POST', 'GET', 'GET', 'GET']);
  assert.deepEqual(ROUTES.map(route => route.granted), [204, 200, 200, 404, 200, 200, 200, 200]);
  const cases = expiryCases();
  assert.equal(cases.length, 6);
  assert.deepEqual(cases.filter(entry => !expiredAtBoundary(entry)).map(entry => entry.offsetMs), [-5000, -5000]);
  assert.ok(cases.filter(entry => expiredAtBoundary(entry)).length === 4);
});

test('inventory inspection rejects a missing module, a bad digest and permission drift', () => {
  assert.equal(inspectInventory(inventoryPayload()).ok, true);
  const missing = inventoryPayload();
  missing.modules.pop();
  assert.ok(inspectInventory(missing).problems.includes('moduleIds'));
  const digest = inventoryPayload();
  digest.modules[0].digest = 'not-a-digest';
  assert.ok(inspectInventory(digest).problems.includes('access.digest'));
  const bare = inventoryPayload();
  bare.modules[0].digest = createHash('sha256').update('access').digest('hex');
  assert.ok(inspectInventory(bare).problems.includes('access.digest'));
  const codes = inventoryPayload();
  codes.modules[0].permissions = codes.modules[0].permissions.filter(permission => permission.id !== 'platform.inventory.read');
  assert.ok(inspectInventory(codes).problems.includes('access.permissionCodes'));
  assert.equal(inspectInventory(null).ok, false);
});

test('matrix subchecks pass against the backend contract simulation without leaking secrets', async () => {
  const world = simulation();
  const records = [];
  const secrets = [fixtures.password];
  await runHttpMatrix({ ...world, record: collector(records) });

  assert.ok(records.length > 100, `expected a rich sweep, got ${records.length}`);
  assert.deepEqual(records.filter(entry => entry.status === 'FAIL'), []);
  const items = new Set(records.map(entry => entry.item));
  for (const item of items) assert.ok([1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12].includes(item), `unexpected item ${item}`);
  for (const item of [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12]) assert.ok(items.has(item), `item ${item} was never asserted`);

  const names = new Set(records.map(entry => entry.name));
  for (const name of ['auth-login-succeeds', 'auth-login-rotation', 'auth-generic-refusals', 'auth-throttle-counters',
    'permissions-tenant-only-grant-absent', 'isolation-cross-tenant-company-rejected',
    'inventory-authorized-read', 'sweep-anonymous-session-routes', 'sweep-bounded-denial-burst',
    'sessions-cap-retains-three', 'sessions-current-revocation-refused', 'sessions-foreign-revocation-applies',
    'error-audit-query-validation', 'error-no-tenant-existence-oracle', 'error-envelope-recovery',
    'audit-inventory-denial-admitted', 'audit-trace-correlation', 'audit-read-denial-admitted',
    'audit-granted-reads-write-nothing',
    'audit-insert-fault-fails-closed', 'audit-fault-recovery-admitted',
    'tx-retention-fixture-isolated', 'tx-retention-fixture-seeded', 'tx-retention-commit-fault-rolls-back',
    'tx-retention-commit-recovery', 'fixture-retention-cleared',
    'sessions-store-failure', 'auth-login-store-outage-refused', 'error-store-outage-envelope',
    'sweep-store-outage-admission', 'error-store-outage-recovery']) {
    assert.ok(names.has(name), `missing check ${name}`);
  }
  assert.equal(records.filter(entry => entry.name.startsWith('session-matrix-')).length, 48);
  for (const name of ['auth-throttle-threshold', 'auth-throttle-header-spoof', 'fixture-throttle-reset', 'auth-throttle-recovery']) {
    assert.ok(records.some(entry => entry.status === 'PASS' && entry.name === name), `missing PASS ${name}`);
  }
  assert.ok(records.some(entry => entry.status === 'PASS' && entry.name === 'auth-login-rotation'));
  assert.ok(records.some(entry => entry.status === 'PASS' && entry.name === 'audit-trace-correlation'));
  assert.equal(world.state.throttle.size, 0);
  assert.equal(world.state.storeOutage, false);
  assert.equal(world.state.restores, 3);
  assert.equal(world.state.fault, false);
  assert.equal(world.state.retention.fault, false);
  assert.equal(world.state.retention.seeded, null);
  assert.equal(world.state.retention.purged, true);
  assert.ok(world.state.attempts.length >= 4);

  const serialized = JSON.stringify(records);
  assert.ok(!serialized.includes(fixtures.password), 'the fixture password must never appear');
  for (const reference of world.state.references) assert.ok(!serialized.includes(reference), 'session references must never appear');
  assert.doesNotMatch(serialized, /AUTHORITY_PRO_SESSION=|XSRF-TOKEN=|\$2[aby]\$1[0-4]\$/);
  for (const entry of records) assert.doesNotThrow(() => validateEvidence(entry, secrets));
});

test('an isolation leak is recorded as FAIL and stops the sweep', async () => {
  const world = simulation({ leakTenantOnlyScope: true });
  const records = [];
  await assert.rejects(runHttpMatrix({ ...world, record: collector(records) }), /CHECK_FAILED/);
  const failure = records.find(entry => entry.status === 'FAIL');
  assert.equal(failure.item, 5);
  assert.equal(failure.name, 'permissions-tenant-only-grant-absent');
  assert.equal(failure.observed.status, 200);
});

test('a throttle that still accepts the correct password fails the threshold check', async () => {
  const world = simulation({ blockedIgnoresThrottle: true });
  const records = [];
  await assert.rejects(runHttpMatrix({ ...world, record: collector(records) }), /CHECK_FAILED/);
  const failure = records.find(entry => entry.status === 'FAIL');
  assert.equal(failure.item, 2);
  assert.equal(failure.name, 'auth-throttle-threshold');
});

test('a spoofed forwarding header that moves the source key fails the header check', async () => {
  const world = simulation({ spoofBypass: true });
  const records = [];
  await assert.rejects(runHttpMatrix({ ...world, record: collector(records) }), /CHECK_FAILED/);
  const failure = records.find(entry => entry.status === 'FAIL');
  assert.equal(failure.item, 2);
  assert.equal(failure.name, 'auth-throttle-header-spoof');
});

test('a session store outage that still answers /me fails the store check', async () => {
  const world = simulation({ storeOutageLeak: 'me' });
  const records = [];
  await assert.rejects(runHttpMatrix({ ...world, record: collector(records) }), /CHECK_FAILED/);
  const failure = records.find(entry => entry.status === 'FAIL');
  assert.equal(failure.item, 3);
  assert.equal(failure.name, 'sessions-store-failure');
});

test('an anonymous leak on a session route is recorded as FAIL under item 12', async () => {
  const world = simulation({ leakAnonymousMe: true });
  const records = [];
  await assert.rejects(runHttpMatrix({ ...world, record: collector(records) }), /CHECK_FAILED/);
  const failure = records.find(entry => entry.status === 'FAIL');
  assert.equal(failure.item, 12);
  assert.equal(failure.name, 'sweep-anonymous-session-routes');
});

test('a dropped just-before session fails the expiry matrix instead of passing silently', async () => {
  const world = simulation();
  const records = [];
  const clock = world.clock;
  const failing = {
    ...world,
    clock: async (jar, actor, unused) => {
      await clock(jar, actor, { kind: 'idle', offsetMs: 0 });
      return { referenceTime: 0 };
    },
  };
  await assert.rejects(runHttpMatrix({ ...failing, record: collector(records) }), /CHECK_FAILED/);
  const failure = records.find(entry => entry.status === 'FAIL');
  assert.equal(failure.item, 3);
  assert.match(failure.name, /^session-matrix-auth-logout-idle-/);
});

test('inventory payload drift is recorded as FAIL under item 7', async () => {
  const payload = inventoryPayload();
  payload.modules[1].lifecycle = 'STARTED';
  const world = simulation({ inventoryPayload: payload });
  const records = [];
  await assert.rejects(runHttpMatrix({ ...world, record: collector(records) }), /CHECK_FAILED/);
  const failure = records.find(entry => entry.status === 'FAIL');
  assert.equal(failure.item, 7);
  assert.equal(failure.name, 'inventory-authorized-read');
  assert.ok(failure.observed.problems.includes('audit.lifecycle'));
});

test('an undefined readiness state fails the boot subcheck under item 1', async () => {
  const world = simulation({ readiness: { status: 500, body: { status: 'UNKNOWN' }, cookies: [] } });
  const records = [];
  await assert.rejects(runHttpMatrix({ ...world, record: collector(records) }), /CHECK_FAILED/);
  const failure = records.find(entry => entry.status === 'FAIL');
  assert.equal(failure.item, 1);
  assert.equal(failure.name, 'owned-backend-probes');
  assert.equal(failure.observed.readinessStatus, 'UNKNOWN');
});

test('scope header helper only emits selected headers', () => {
  assert.deepEqual(scopeHeaders({ tenant: fixtures.tenantA }), { 'X-Authority-Tenant': fixtures.tenantA });
  assert.deepEqual(scopeHeaders({ tenant: fixtures.tenantA, company: fixtures.companyA, site: fixtures.siteA }),
    { 'X-Authority-Tenant': fixtures.tenantA, 'X-Authority-Company': fixtures.companyA, 'X-Authority-Site': fixtures.siteA });
  assert.deepEqual(scopeHeaders(), {});
});

test('problem envelope validation rejects drift and tool leaks', () => {
  const good = problem(400, 'AUDIT_QUERY_INVALID');
  assert.deepEqual(envelopeProblems(good, { status: 400, code: 'AUDIT_QUERY_INVALID' }), []);
  assert.ok(envelopeProblems({ ...good, status: 500 }, { status: 400, code: 'AUDIT_QUERY_INVALID' }).includes('status'));
  const badType = problem(400, 'AUDIT_QUERY_INVALID');
  badType.body.type = 'about:blank';
  assert.ok(envelopeProblems(badType, { status: 400, code: 'AUDIT_QUERY_INVALID' }).includes('type'));
  const noTrace = problem(400, 'AUDIT_QUERY_INVALID');
  delete noTrace.body.traceId;
  assert.ok(envelopeProblems(noTrace, { status: 400, code: 'AUDIT_QUERY_INVALID' }).includes('traceId'));
  const leak = problem(400, 'AUDIT_QUERY_INVALID');
  leak.body.detail = 'org.postgresql.util.PSQLException at com.authoritypro';
  assert.ok(envelopeProblems(leak, { status: 400, code: 'AUDIT_QUERY_INVALID' }).includes('leak'));
  assert.ok(echoes({ body: { detail: 'x l08-marker y' } }, 'l08-marker'));
  assert.equal(echoes({ body: { detail: 'safe' } }, 'l08-marker'), false);
});

test('a denial that leaves no audit admission fails item 8', async () => {
  const world = simulation();
  const records = [];
  await assert.rejects(runHttpMatrix({ ...world,
    auditCounts: async () => ({ attempts: {}, latest: null, tenantRecords: 0, controlPlaneRecords: 0 }),
    record: collector(records) }), /CHECK_FAILED/);
  const failure = records.find(entry => entry.status === 'FAIL');
  assert.equal(failure.item, 8);
  assert.equal(failure.name, 'audit-inventory-denial-admitted');
});

test('a fault drop refusal aborts the sweep and never hides the fault', async () => {
  const world = simulation();
  const records = [];
  const control = world.auditFault;
  let turnedOn = false;
  await assert.rejects(runHttpMatrix({ ...world,
    auditFault: async kind => {
      if (kind === 'on') turnedOn = true;
      if (kind === 'off') throw new Error('AUDIT_FAULT_CLEANUP_FAILED');
      return control(kind);
    },
    record: collector(records) }), /AUDIT_FAULT_CLEANUP_FAILED/);
  assert.equal(turnedOn, true);
  assert.equal(world.state.fault, true);
});

test('a commit fault that still commits is recorded as FAIL under item 10', async () => {
  const world = simulation();
  const records = [];
  await assert.rejects(runHttpMatrix({ ...world,
    retention: { ...world.retention,
      execute: async () => ({ deleted: { tenant_records: 1, control_plane_records: 1, security_attempts: 1 } }) },
    record: collector(records) }), /CHECK_FAILED/);
  const failure = records.find(entry => entry.status === 'FAIL');
  assert.equal(failure.item, 10);
  assert.equal(failure.name, 'tx-retention-commit-fault-rolls-back');
});

test('a recovery that leaves the seeded rows is recorded as FAIL under item 10', async () => {
  const world = simulation();
  const records = [];
  await assert.rejects(runHttpMatrix({ ...world,
    retention: { ...world.retention,
      state: async () => ({ controlPresent: 1, attemptPresent: 1, tenantPresent: 1,
        proofPresent: false, proofMetadata: null }) },
    record: collector(records) }), /CHECK_FAILED/);
  const failure = records.find(entry => entry.status === 'FAIL');
  assert.equal(failure.item, 10);
  assert.equal(failure.name, 'tx-retention-commit-recovery');
});
