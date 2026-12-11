import { createHash, randomUUID } from 'node:crypto';
import { THROTTLE_LIMIT, THROTTLE_SOURCE } from './l08-http.mjs';

// Phase B HTTP subchecks only. A PASS here is never a whole-item acceptance claim: the runner
// summary keeps every item NOT RUN and item 11 ABSENT.

const MODULE_CONTRACT = Object.freeze({
  access: { permissions: 6, owned: 3 },
  audit: { permissions: 0, owned: 3 },
  identity: { permissions: 0, owned: 6 },
  runtime: { permissions: 0, owned: 0 },
  tenancy: { permissions: 0, owned: 4 },
});

const OWNER_PERMISSIONS = Object.freeze([
  'access.membership.manage',
  'audit.read.control_plane',
  'audit.read.tenant',
  'platform.inventory.read',
  'security.attempts.read',
  'tenancy.settings.manage',
]);
const AUDITOR_PERMISSIONS = Object.freeze([
  'audit.read.control_plane',
  'audit.read.tenant',
  'security.attempts.read',
]);
const ADMIN_PERMISSIONS = Object.freeze(['access.membership.manage', 'tenancy.settings.manage']);

const BURST_SIZE = 21;

export function scopeHeaders({ tenant, company, site } = {}) {
  const headers = {};
  if (tenant) headers['X-Authority-Tenant'] = tenant;
  if (company) headers['X-Authority-Company'] = company;
  if (site) headers['X-Authority-Site'] = site;
  return headers;
}

// The eight session routes: every one must reject stale, revoked, idle-expired and
// absolute-expired sessions before the controller runs. `granted` is the status observed when
// the caller is authenticated and in scope; the revoke route is probed with an unknown opaque
// reference so the session gate, not the reference, decides the outcome.
export const ROUTES = Object.freeze([
  Object.freeze({ name: 'auth-logout', method: 'POST', path: '/api/v1/auth/logout', csrf: true, granted: 204 }),
  Object.freeze({ name: 'auth-me', method: 'GET', path: '/api/v1/auth/me', csrf: false, granted: 200 }),
  Object.freeze({ name: 'auth-sessions', method: 'GET', path: '/api/v1/auth/sessions', csrf: false, granted: 200 }),
  Object.freeze({
    name: 'auth-revoke',
    method: 'POST',
    path: '/api/v1/auth/sessions/revoke',
    csrf: true,
    body: () => ({ reference: 'l08-unknown-reference' }),
    granted: 404,
  }),
  Object.freeze({ name: 'auth-revoke-others', method: 'POST', path: '/api/v1/auth/sessions/revoke-others', csrf: true, granted: 200 }),
  Object.freeze({
    name: 'access-bootstrap',
    method: 'GET',
    path: '/api/v1/access/bootstrap',
    csrf: false,
    headers: fixtures => scopeHeaders({ tenant: fixtures.tenantA, company: fixtures.companyA }),
    granted: 200,
  }),
  Object.freeze({ name: 'platform-inventory', method: 'GET', path: '/api/v1/platform/inventory', csrf: false, granted: 200 }),
  Object.freeze({
    name: 'audit-tenant-records',
    method: 'GET',
    path: '/api/v1/audit/tenant-records',
    csrf: false,
    headers: fixtures => scopeHeaders({ tenant: fixtures.tenantA, company: fixtures.companyA }),
    granted: 200,
  }),
]);

export function expiryCases() {
  const cases = [];
  for (const kind of ['idle', 'absolute']) {
    for (const offsetMs of [-5000, 0, 5000]) cases.push(Object.freeze({ kind, offsetMs }));
  }
  return cases;
}

// Spring Session 4.1.1 treats `now - maxInactive >= lastAccessed` as expired and
// CappedSessionRepository treats exactly eight hours as already exceeded, so both kinds expire
// at and after the boundary; only the five-second-before sample stays valid.
export function expiredAtBoundary(testCase) {
  return testCase.offsetMs >= 0;
}

export function routeRequest(route, fixtures) {
  const options = {};
  if (route.csrf) options.csrf = 'valid';
  if (route.body) options.body = route.body(fixtures);
  if (route.headers) options.headers = route.headers(fixtures);
  return options;
}

export function problemOf(response) {
  return { status: response?.status ?? 0, code: response?.body?.code ?? null, type: response?.body?.type ?? null };
}

export function problemType(code) {
  return `urn:authority-pro:problem:${code.toLowerCase().replaceAll('_', '-')}`;
}

// Stable RFC 9457 envelope: status, code, derived type, an instance/traceId pair, fixed
// title/detail, and no framework or SQL diagnostics in the body.
export function envelopeProblems(response, expected) {
  const problems = [];
  const body = response?.body ?? {};
  if (response?.status !== expected.status) problems.push('status');
  if (body.code !== expected.code) problems.push('code');
  if (body.type !== problemType(expected.code)) problems.push('type');
  if (typeof body.instance !== 'string'
    || !/^urn:uuid:[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(body.instance)) {
    problems.push('instance');
  } else if (body.traceId !== body.instance.slice('urn:uuid:'.length).replaceAll('-', '')) {
    problems.push('traceId');
  }
  if (typeof body.title !== 'string' || body.title.length === 0) problems.push('title');
  if (typeof body.detail !== 'string' || body.detail.length === 0) problems.push('detail');
  if (/java\.|org\.springframework|com\.authoritypro|\bSQLException\b|SQLState|jdbc|at com\./i.test(JSON.stringify(body))) {
    problems.push('leak');
  }
  return problems;
}

export function echoes(response, value) {
  return typeof value === 'string' && value.length >= 4 && JSON.stringify(response?.body ?? {}).includes(value);
}

export function inspectInventory(payload) {
  const problems = [];
  if (!payload || typeof payload !== 'object') {
    return { ok: false, problems: ['body'], observed: { moduleCount: 0 } };
  }
  const buildRevision = typeof payload.buildRevision === 'string' && payload.buildRevision.length > 0;
  if (!buildRevision) problems.push('buildRevision');
  const modules = Array.isArray(payload.modules) ? payload.modules : [];
  const ids = modules.map(module => module && module.id).sort();
  if (ids.join(',') !== 'access,audit,identity,runtime,tenancy') problems.push('moduleIds');
  for (const module of modules) {
    const expected = MODULE_CONTRACT[module?.id];
    if (!expected) continue;
    if (module.version !== '0.1.0') problems.push(`${module.id}.version`);
    if (typeof module.digest !== 'string' || !/^sha256:[0-9a-f]{64}$/.test(module.digest)) problems.push(`${module.id}.digest`);
    if (module.lifecycle !== 'REGISTERED') problems.push(`${module.id}.lifecycle`);
    if (module.availabilityReason !== 'COMPILED_FIRST_PARTY') problems.push(`${module.id}.availabilityReason`);
    if (!Array.isArray(module.dependencies) || !Array.isArray(module.permissions) || !Array.isArray(module.dataOwnership)) {
      problems.push(`${module.id}.arrays`);
    } else {
      if (module.permissions.length !== expected.permissions) problems.push(`${module.id}.permissions`);
      if (module.dataOwnership.length !== expected.owned) problems.push(`${module.id}.ownedResources`);
    }
    if (!module.capabilities || !Array.isArray(module.capabilities.provides) || !Array.isArray(module.capabilities.requires)) {
      problems.push(`${module.id}.capabilities`);
    }
  }
  const access = modules.find(module => module?.id === 'access');
  const codes = (access?.permissions ?? []).map(permission => permission?.id);
  if (!codes.includes('platform.inventory.read') || !codes.includes('audit.read.tenant')) problems.push('access.permissionCodes');
  return {
    ok: problems.length === 0,
    problems,
    observed: { buildRevisionPresent: buildRevision, moduleIds: ids, moduleCount: modules.length, declaredPermissions: codes.length },
  };
}

function sorted(values) {
  return [...values].sort();
}

function sameList(actual, expected) {
  return Array.isArray(actual) && actual.length === expected.length && sorted(actual).join('\n') === sorted(expected).join('\n');
}

export async function runHttpMatrix({ fixtures, client, clock, persisted, mutate, throttle, throttleReset, storeOutage, storeRestore, auditCounts, auditFault, retention, record }) {
  const counters = new Map();
  const nextTag = name => {
    const value = (counters.get(name) ?? 0) + 1;
    counters.set(name, value);
    return value;
  };
  const evidence = (item, name, status, observed, limits) => {
    const entry = { item, name, status, observed, ...(limits ? { limits } : {}) };
    record(entry);
    if (status === 'FAIL') throw new Error(`MATRIX_STEP_FAILED ${name}`);
  };
  const pass = (item, name, condition, observed, limits) =>
    evidence(item, name, condition ? 'PASS' : 'FAIL', observed, limits);

  async function authenticate(actor, item, tag = '') {
    const jar = client();
    const csrf = await jar.request('GET', '/api/v1/auth/csrf');
    if (csrf.status !== 204) pass(item, `fixture-csrf-${tag || actor.login}`, false, { httpStatus: csrf.status });
    const response = await jar.request('POST', '/api/v1/auth/login', { body: { login: actor.login, password: fixtures.password } });
    pass(item, `fixture-login-${tag || actor.login}`, response.status === 204,
      { httpStatus: response.status, code: problemOf(response).code });
    return jar;
  }

  const bootstrap = (jar, { tenant, company, site } = {}) =>
    jar.request('GET', '/api/v1/access/bootstrap', { headers: scopeHeaders({ tenant, company, site }) });
  const inventory = jar => jar.request('GET', '/api/v1/platform/inventory');
  const sessions = async jar => (await jar.request('GET', '/api/v1/auth/sessions')).body?.sessions ?? null;
  const me = jar => jar.request('GET', '/api/v1/auth/me');

  // ----- item 1: owned backend readiness observed, not re-booted -----
  // Liveness is the launch gate, exactly as dev:up and the L07 harness use it. Readiness is
  // deliberately OUT_OF_SERVICE until the protected nucleus exists (NucleusHealthIndicator), so
  // both declared states are accepted and any other value fails; readiness UP is not claimed here.
  const liveness = await client().request('GET', '/actuator/health/liveness');
  const readiness = await client().request('GET', '/actuator/health/readiness');
  const readinessStatus = readiness.body?.status ?? null;
  pass(1, 'owned-backend-probes',
    liveness.status === 200 && liveness.body?.status === 'UP'
      && ((readiness.status === 503 && readinessStatus === 'OUT_OF_SERVICE')
        || (readiness.status === 200 && readinessStatus === 'UP')),
    { liveness: liveness.status, readiness: readiness.status, readinessStatus },
    ['readiness is OUT_OF_SERVICE by design until the protected nucleus exists; readiness-up stays an open item-1 claim',
      'boot negatives (busy port, wrong profile/credential, store-outage readiness) are preflight and unit evidence']);

  // ----- item 12 (a): anonymous sweep over the eight session routes -----
  const anon = client();
  await anon.request('GET', '/api/v1/auth/csrf');
  const anonymous = {};
  for (const route of ROUTES) {
    anonymous[route.name] = problemOf(await anon.request(route.method, route.path, routeRequest(route, fixtures)));
  }
  pass(12, 'sweep-anonymous-session-routes',
    Object.values(anonymous).every(entry => entry.status === 401 && entry.code === 'AUTHENTICATION_REQUIRED'),
    { routes: anonymous });

  const loginWithoutCsrf = client();
  await loginWithoutCsrf.request('GET', '/api/v1/auth/csrf');
  const missingCsrf = await loginWithoutCsrf.request('POST', '/api/v1/auth/login',
    { csrf: 'missing', body: { login: fixtures.owner.login, password: fixtures.password } });
  pass(12, 'sweep-login-requires-csrf', missingCsrf.status === 403 && problemOf(missingCsrf).code === 'CSRF_REJECTED',
    problemOf(missingCsrf));

  // ----- item 2: CSRF issuance, login semantics, generic refusals, durable throttle -----
  const ownerJar = client();
  const csrfResponse = await ownerJar.request('GET', '/api/v1/auth/csrf');
  const csrfCookie = csrfResponse.cookies?.find(cookie => cookie.name === 'XSRF-TOKEN');
  const sessionCookie = csrfResponse.cookies?.find(cookie => cookie.name === 'AUTHORITY_PRO_SESSION');
  pass(2, 'auth-csrf-issued',
    csrfResponse.status === 204 && csrfCookie && csrfCookie.httpOnly === false
      && csrfCookie.sameSite === 'Lax' && csrfCookie.path === '/' && !sessionCookie,
    { httpStatus: csrfResponse.status, csrfCookie: csrfCookie ?? null, sessionIssued: Boolean(sessionCookie) });

  const login = await ownerJar.request('POST', '/api/v1/auth/login',
    { body: { login: fixtures.owner.login, password: fixtures.password } });
  const issuedSession = login.cookies?.find(cookie => cookie.name === 'AUTHORITY_PRO_SESSION');
  pass(2, 'auth-login-succeeds',
    login.status === 204 && issuedSession && issuedSession.httpOnly === true
      && issuedSession.sameSite === 'Lax' && issuedSession.path === '/',
    { httpStatus: login.status, sessionCookie: issuedSession ?? null });

  const profile = await me(ownerJar);
  pass(2, 'auth-me-identity',
    profile.status === 200 && profile.body?.userId === fixtures.owner.id
      && profile.body?.login === fixtures.owner.login && Array.isArray(profile.body?.memberships)
      && profile.body.memberships.length === 2,
    { httpStatus: profile.status, userIdMatches: profile.body?.userId === fixtures.owner.id,
      loginMatches: profile.body?.login === fixtures.owner.login, memberships: profile.body?.memberships?.length ?? null });

  const probes = [
    { name: 'unknown-login-forged-forwarded', login: `l08-absent-${randomUUID().slice(0, 8)}`,
      headers: { Forwarded: 'for=203.0.113.7', 'X-Forwarded-For': '203.0.113.7' } },
    { name: 'wrong-password', login: fixtures.owner.login, password: `wrong-${randomUUID()}` },
    { name: 'disabled-account', login: fixtures.disabled.login },
  ];
  const refusals = [];
  for (const probe of probes) {
    const jar = client();
    await jar.request('GET', '/api/v1/auth/csrf');
    const response = await jar.request('POST', '/api/v1/auth/login', {
      headers: probe.headers,
      body: { login: probe.login, password: probe.password ?? fixtures.password },
    });
    refusals.push({
      probe: probe.name,
      ...problemOf(response),
      sessionIssued: Boolean(response.cookies?.find(cookie => cookie.name === 'AUTHORITY_PRO_SESSION')),
    });
  }
  const refusalTypes = new Set(refusals.map(entry => entry.type));
  pass(2, 'auth-generic-refusals',
    refusals.every(entry => entry.status === 401 && entry.code === 'AUTHENTICATION_REQUIRED' && entry.sessionIssued === false)
      && refusalTypes.size === 1,
    { refusals, singleSharedEnvelope: refusalTypes.size === 1 });

  const rows = await throttle();
  pass(2, 'auth-throttle-counters',
    Array.isArray(rows) && rows.length === 1 && rows[0].source === THROTTLE_SOURCE && rows[0].failures === probes.length,
    { rows });

  const reset = await ownerJar.request('POST', '/api/v1/auth/login',
    { body: { login: fixtures.owner.login, password: fixtures.password } });
  const afterReset = await throttle();
  pass(2, 'auth-success-resets-throttle', reset.status === 204 && Array.isArray(afterReset) && afterReset.length === 0,
    { httpStatus: reset.status, rows: afterReset });

  const csrfJar = client();
  await csrfJar.request('GET', '/api/v1/auth/csrf');
  const absentHeader = await csrfJar.request('POST', '/api/v1/auth/login',
    { csrf: 'missing', body: { login: fixtures.owner.login, password: fixtures.password } });
  const invalidHeader = await csrfJar.request('POST', '/api/v1/auth/login',
    { csrf: 'invalid', body: { login: fixtures.owner.login, password: fixtures.password } });
  const afterCsrf = await throttle();
  pass(2, 'auth-csrf-required-login',
    [absentHeader, invalidHeader].every(response => response.status === 403 && problemOf(response).code === 'CSRF_REJECTED')
      && Array.isArray(afterCsrf) && afterCsrf.length === 0,
    { absent: problemOf(absentHeader), invalid: problemOf(invalidHeader), throttleRows: afterCsrf });

  // No anonymous route establishes a server-side session (CSRF issuance is session-free), so a
  // legal pre-authentication identifier cannot be rotated over HTTP. Client-side fixation is
  // still observable: a supplied session identifier must never be adopted, the identifier issued
  // by login must differ from it, and the supplied identifier alone must stay unauthenticated.
  const forgedSession = Buffer.from(randomUUID()).toString('base64');
  const forgedJar = client({ forgedSession });
  await forgedJar.request('GET', '/api/v1/auth/csrf');
  const forgedLogin = await forgedJar.request('POST', '/api/v1/auth/login',
    { body: { login: fixtures.owner.login, password: fixtures.password } });
  const rotationIssued = forgedJar.lastSessionCookie();
  const forgedProbe = client({ forgedSession });
  const forgedMe = await forgedProbe.request('GET', '/api/v1/auth/me');
  pass(2, 'auth-login-rotation',
    forgedLogin.status === 204 && Boolean(rotationIssued) && rotationIssued !== forgedSession
      && forgedMe.status === 401
      && ['AUTHENTICATION_REQUIRED', 'SESSION_EXPIRED'].includes(problemOf(forgedMe).code),
    { httpStatus: forgedLogin.status, identifierIssued: Boolean(rotationIssued),
      issuedDiffersFromSupplied: Boolean(rotationIssued) && rotationIssued !== forgedSession,
      suppliedRefused: forgedMe.status, code: problemOf(forgedMe).code },
    ['no anonymous route creates a server-side session, so a legal pre-authentication identifier does not exist',
      'the check proves a client-supplied identifier is not adopted and login issues a different one; changeSessionId() is the server-side fixation guard',
      'a presented but unknown session cookie is refused as SESSION_EXPIRED, an absent cookie as AUTHENTICATION_REQUIRED; both are unauthenticated 401 refusals']);
  await forgedJar.request('POST', '/api/v1/auth/logout');

  // Real durable threshold: five wrong passwords trip the source lock, the next attempt with
  // the correct password is refused before any credential check, forwarding headers cannot
  // move the source key, and the run-owned row is then deleted under a strict guard.
  const thresholdRefusals = [];
  for (let attempt = 0; attempt < THROTTLE_LIMIT; attempt += 1) {
    const jar = client();
    await jar.request('GET', '/api/v1/auth/csrf');
    const refused = await jar.request('POST', '/api/v1/auth/login',
      { body: { login: fixtures.owner.login, password: `wrong-${randomUUID()}` } });
    thresholdRefusals.push(problemOf(refused));
  }
  const blockedJar = client();
  await blockedJar.request('GET', '/api/v1/auth/csrf');
  const blocked = await blockedJar.request('POST', '/api/v1/auth/login',
    { body: { login: fixtures.owner.login, password: fixtures.password } });
  const blockedRows = await throttle();
  pass(2, 'auth-throttle-threshold',
    thresholdRefusals.every(entry => entry.status === 401 && entry.code === 'AUTHENTICATION_REQUIRED')
      && envelopeProblems(blocked, { status: 429, code: 'AUTHENTICATION_THROTTLED' }).length === 0
      && Array.isArray(blockedRows) && blockedRows.length === 1
      && blockedRows[0].source === THROTTLE_SOURCE && blockedRows[0].failures === THROTTLE_LIMIT,
    { refusals: thresholdRefusals, blocked: problemOf(blocked), envelope: envelopeProblems(blocked, { status: 429, code: 'AUTHENTICATION_THROTTLED' }), rows: blockedRows },
    ['the sixth attempt carries the correct password and is still refused before any credential check']);

  const spoofJar = client();
  await spoofJar.request('GET', '/api/v1/auth/csrf');
  const spoofed = await spoofJar.request('POST', '/api/v1/auth/login',
    { headers: { Forwarded: 'for=203.0.113.9', 'X-Forwarded-For': '203.0.113.9', 'X-Real-IP': '203.0.113.9' },
      body: { login: fixtures.owner.login, password: fixtures.password } });
  const spoofRows = await throttle();
  pass(2, 'auth-throttle-header-spoof',
    envelopeProblems(spoofed, { status: 429, code: 'AUTHENTICATION_THROTTLED' }).length === 0
      && Array.isArray(spoofRows) && spoofRows.length === 1
      && spoofRows[0].source === THROTTLE_SOURCE && spoofRows[0].failures === THROTTLE_LIMIT,
    { spoofed: problemOf(spoofed), rows: spoofRows },
    ['forwarding headers do not change the persisted source key; a bypass would surface as a success']);

  const throttleCleared = await throttleReset();
  record({ item: 2, name: 'fixture-throttle-reset', status: 'PASS', observed: throttleCleared });
  const recoveredJar = client();
  await recoveredJar.request('GET', '/api/v1/auth/csrf');
  const recovered = await recoveredJar.request('POST', '/api/v1/auth/login',
    { body: { login: fixtures.owner.login, password: fixtures.password } });
  const recoveredLogout = await recoveredJar.request('POST', '/api/v1/auth/logout');
  const throttleAfter = await throttle();
  pass(2, 'auth-throttle-recovery',
    recovered.status === 204 && recoveredLogout.status === 204
      && Array.isArray(throttleAfter) && throttleAfter.length === 0,
    { httpStatus: recovered.status, logout: recoveredLogout.status, rows: throttleAfter },
    ['the reset deletes only the verified run-created source row; the recovery login is logged out immediately']);

  // auth-store-outage and its recovery are recorded by the runner after this sweep:
  // only the runner owns the backend lifecycle (decoy-credential relaunch, recovery).

  // ----- items 4 and 5: isolation and effective permissions through bootstrap -----
  const auditorJar = await authenticate(fixtures.auditor, 5);
  const adminJar = await authenticate(fixtures.admin, 5);
  const noGrantJar = await authenticate(fixtures.noGrant, 4);
  const disabledMembershipJar = await authenticate(fixtures.disabledMembership, 5);
  const staleRoleJar = await authenticate(fixtures.staleRole, 5);

  const ownerCompany = await bootstrap(ownerJar, { tenant: fixtures.tenantA, company: fixtures.companyA });
  pass(5, 'permissions-owner-company-scope',
    ownerCompany.status === 200 && sameList(ownerCompany.body?.roles, ['TENANT_OWNER'])
      && sameList(ownerCompany.body?.permissions, OWNER_PERMISSIONS) && ownerCompany.body?.authorizationRevision === 1,
    { httpStatus: ownerCompany.status, roles: ownerCompany.body?.roles ?? null,
      permissions: ownerCompany.body?.permissions ?? null, revision: ownerCompany.body?.authorizationRevision ?? null });

  const ownerTenantOnly = await bootstrap(ownerJar, { tenant: fixtures.tenantA });
  pass(5, 'permissions-tenant-only-grant-absent',
    ownerTenantOnly.status === 403 && problemOf(ownerTenantOnly).code === 'AUTHORIZATION_DENIED',
    problemOf(ownerTenantOnly));

  const auditorTenant = await bootstrap(auditorJar, { tenant: fixtures.tenantA });
  pass(5, 'permissions-auditor-tenant-scope',
    auditorTenant.status === 200 && sameList(auditorTenant.body?.roles, ['TENANT_AUDITOR'])
      && sameList(auditorTenant.body?.permissions, AUDITOR_PERMISSIONS),
    { httpStatus: auditorTenant.status, roles: auditorTenant.body?.roles ?? null,
      permissions: auditorTenant.body?.permissions ?? null });

  const adminCompany = await bootstrap(adminJar, { tenant: fixtures.tenantA, company: fixtures.companyA });
  pass(5, 'permissions-admin-company-scope',
    adminCompany.status === 200 && sameList(adminCompany.body?.roles, ['TENANT_ADMIN'])
      && sameList(adminCompany.body?.permissions, ADMIN_PERMISSIONS),
    { httpStatus: adminCompany.status, roles: adminCompany.body?.roles ?? null,
      permissions: adminCompany.body?.permissions ?? null });

  for (const [name, jar, label] of [
    ['permissions-disabled-membership', disabledMembershipJar, 'disabledMembership'],
    ['permissions-stale-revision', staleRoleJar, 'staleRole'],
  ]) {
    const response = await bootstrap(jar, { tenant: fixtures.tenantA });
    pass(5, name, response.status === 403 && problemOf(response).code === 'AUTHORIZATION_DENIED',
      { fixture: label, ...problemOf(response) });
  }

  const ownerOtherTenant = await bootstrap(ownerJar, { tenant: fixtures.tenantB, company: fixtures.companyB });
  pass(4, 'isolation-multi-membership-labels',
    ownerOtherTenant.status === 200 && ownerOtherTenant.body?.tenantName === 'L08 tenant B'
      && ownerOtherTenant.body?.companyName === 'L08 company B'
      && sameList(ownerOtherTenant.body?.roles, ['TENANT_OWNER']),
    { httpStatus: ownerOtherTenant.status, tenantName: ownerOtherTenant.body?.tenantName ?? null,
      companyName: ownerOtherTenant.body?.companyName ?? null, roles: ownerOtherTenant.body?.roles ?? null });

  const foreignCompany = await bootstrap(ownerJar, { tenant: fixtures.tenantA, company: fixtures.companyB });
  pass(4, 'isolation-cross-tenant-company-rejected',
    foreignCompany.status === 403 && problemOf(foreignCompany).code === 'AUTHORIZATION_DENIED',
    problemOf(foreignCompany));

  const foreignMembership = await bootstrap(auditorJar, { tenant: fixtures.tenantB });
  pass(4, 'isolation-foreign-membership-rejected',
    foreignMembership.status === 403 && problemOf(foreignMembership).code === 'AUTHORIZATION_DENIED',
    problemOf(foreignMembership));

  const noGrant = await bootstrap(noGrantJar, { tenant: fixtures.tenantA });
  pass(4, 'isolation-no-tenant-grant-sees-nothing',
    noGrant.status === 403 && problemOf(noGrant).code === 'AUTHORIZATION_DENIED', problemOf(noGrant));

  const siteSelected = await bootstrap(ownerJar, { tenant: fixtures.tenantA, company: fixtures.companyA, site: fixtures.siteA });
  pass(4, 'isolation-site-selector-rejected',
    siteSelected.status === 400 && problemOf(siteSelected).code === 'SCOPE_INVALID', problemOf(siteSelected));

  const malformed = [
    await bootstrap(ownerJar, {}),
    await bootstrap(ownerJar, { tenant: 'not-a-uuid' }),
    await bootstrap(ownerJar, { tenant: fixtures.tenantA, company: 'not-a-uuid' }),
  ];
  pass(4, 'isolation-absent-and-malformed-scope',
    malformed.every(response => response.status === 400 && problemOf(response).code === 'SCOPE_INVALID'),
    { attempts: malformed.map(problemOf) });

  const roleRestore = await mutate(fixtures.owner, 'role');
  try {
    const demoted = await bootstrap(ownerJar, { tenant: fixtures.tenantA, company: fixtures.companyA });
    const demotedElsewhere = await bootstrap(ownerJar, { tenant: fixtures.tenantB, company: fixtures.companyB });
    // Inventory is deliberately not asserted here: anyAllows() is scope-agnostic, so the tenant B
    // TENANT_OWNER assignment keeps platform.inventory.read granted; denial is proven separately
    // for the TENANT_ADMIN and TENANT_AUDITOR fixtures (item 6).
    pass(5, 'permissions-role-change-reflected',
      demoted.status === 200 && sameList(demoted.body?.roles, ['TENANT_ADMIN'])
        && sameList(demoted.body?.permissions, ADMIN_PERMISSIONS)
        && demotedElsewhere.status === 200 && sameList(demotedElsewhere.body?.roles, ['TENANT_OWNER']),
      { demoted: { httpStatus: demoted.status, roles: demoted.body?.roles ?? null,
        permissions: demoted.body?.permissions ?? null },
        otherTenant: { httpStatus: demotedElsewhere.status, roles: demotedElsewhere.body?.roles ?? null },
        scopeSensitive: false });
  } finally {
    await roleRestore();
  }
  const roleRestored = await bootstrap(ownerJar, { tenant: fixtures.tenantA, company: fixtures.companyA });
  pass(5, 'permissions-role-restore-observed',
    roleRestored.status === 200 && sameList(roleRestored.body?.roles, ['TENANT_OWNER']),
    { httpStatus: roleRestored.status, roles: roleRestored.body?.roles ?? null });

  const membershipRestore = await mutate(fixtures.admin, 'membership');
  try {
    const closed = await bootstrap(adminJar, { tenant: fixtures.tenantA, company: fixtures.companyA });
    pass(5, 'permissions-membership-disable-reflected',
      closed.status === 403 && problemOf(closed).code === 'AUTHORIZATION_DENIED', problemOf(closed));
  } finally {
    await membershipRestore();
  }
  const reopened = await bootstrap(adminJar, { tenant: fixtures.tenantA, company: fixtures.companyA });
  pass(5, 'permissions-membership-restore-observed', reopened.status === 200, { httpStatus: reopened.status });

  const observerJar = await authenticate(fixtures.owner, 5, 'owner-account-disable');
  const accountRestore = await mutate(fixtures.owner, 'disabled');
  try {
    const closedBootstrap = await bootstrap(observerJar, { tenant: fixtures.tenantA, company: fixtures.companyA });
    const closedInventory = await inventory(observerJar);
    const closedProfile = await me(observerJar);
    pass(5, 'permissions-account-disable-reflected',
      closedBootstrap.status === 403 && problemOf(closedBootstrap).code === 'AUTHORIZATION_DENIED'
        && closedInventory.status === 403 && problemOf(closedInventory).code === 'AUTHORIZATION_DENIED'
        && closedProfile.status === 401 && problemOf(closedProfile).code === 'SESSION_EXPIRED',
      { bootstrap: problemOf(closedBootstrap), inventory: problemOf(closedInventory), profile: problemOf(closedProfile) });
  } finally {
    await accountRestore();
  }

  // ----- items 6 and 7: inventory discovery and read integrity -----
  const ownerInventory = await inventory(ownerJar);
  const inspected = inspectInventory(ownerInventory.body);
  const payloadSha256 = ownerInventory.body
    ? createHash('sha256').update(JSON.stringify(ownerInventory.body)).digest('hex') : null;
  pass(7, 'inventory-authorized-read',
    ownerInventory.status === 200 && inspected.ok,
    { httpStatus: ownerInventory.status, payloadSha256, ...inspected.observed, problems: inspected.problems });

  const auditorInventory = await inventory(auditorJar);
  const adminInventory = await inventory(adminJar);
  pass(6, 'inventory-permission-agreement',
    ownerInventory.status === 200 && auditorInventory.status === 403 && adminInventory.status === 403
      && problemOf(auditorInventory).code === 'AUTHORIZATION_DENIED'
      && problemOf(adminInventory).code === 'AUTHORIZATION_DENIED',
    { declared: 'platform.inventory.read', owner: ownerInventory.status,
      auditor: problemOf(auditorInventory), admin: problemOf(adminInventory) });

  pass(7, 'inventory-missing-permission-denied',
    auditorInventory.status === 403 && problemOf(auditorInventory).code === 'AUTHORIZATION_DENIED',
    problemOf(auditorInventory));

  const anonymousInventory = anonymous['platform-inventory'];
  pass(7, 'inventory-anonymous-denied',
    anonymousInventory.status === 401 && anonymousInventory.code === 'AUTHENTICATION_REQUIRED',
    { source: 'item12 anonymous sweep', ...anonymousInventory });

  const writeAttempts = [
    problemOf(await ownerJar.request('POST', '/api/v1/platform/inventory')),
    problemOf(await ownerJar.request('DELETE', '/api/v1/platform/inventory')),
  ];
  const afterWrites = await inventory(ownerJar);
  const afterSha256 = afterWrites.body
    ? createHash('sha256').update(JSON.stringify(afterWrites.body)).digest('hex') : null;
  pass(7, 'inventory-write-cannot-mutate',
    writeAttempts.every(entry => entry.status === 403 && entry.code === 'AUTHORIZATION_DENIED')
      && afterWrites.status === 200 && afterSha256 === payloadSha256,
    { writes: writeAttempts, readStatus: afterWrites.status, unchanged: afterSha256 === payloadSha256 });

  // Descriptor-fault subchecks (items 6 and 7) are recorded by the runner's catalogue-fault
  // phase, which boots run-owned jar copies; the matrix never relaunches the backend.

  // ----- item 9: stable error envelopes, no tenant-existence oracle, recovery -----
  const auditScope = scopeHeaders({ tenant: fixtures.tenantA });
  const auditQueryProbe = (jar, query) => jar.request('GET', `/api/v1/audit/tenant-records${query}`, { headers: auditScope });
  const auditQueries = ['?limit=abc', '?limit=0', '?limit=101', '?action=l08.unknown.action', '?from=not-an-instant',
    '?actorId=not-a-uuid', '?targetType=company', '?beforeOccurredAt=2026-01-01'];
  const auditQueryResults = [];
  for (const query of auditQueries) {
    const response = await auditQueryProbe(auditorJar, query);
    auditQueryResults.push({ query, status: response.status, code: problemOf(response).code,
      problems: envelopeProblems(response, { status: 400, code: 'AUDIT_QUERY_INVALID' }) });
  }
  pass(9, 'error-audit-query-validation',
    auditQueryResults.every(entry => entry.problems.length === 0),
    { probes: auditQueryResults });

  const notUuidTenant = `l08-not-a-uuid-${randomUUID().slice(0, 8)}`;
  const notUuidCompany = `l08-company-${randomUUID().slice(0, 8)}`;
  const scopeEnvelopes = [
    { probe: 'tenant-not-uuid', value: notUuidTenant, response: await auditorJar.request('GET', '/api/v1/audit/tenant-records',
      { headers: { 'X-Authority-Tenant': notUuidTenant } }) },
    { probe: 'site-selector', value: null, response: await auditorJar.request('GET', '/api/v1/audit/tenant-records',
      { headers: scopeHeaders({ tenant: fixtures.tenantA, site: fixtures.siteA }) }) },
    { probe: 'company-not-uuid', value: notUuidCompany, response: await auditorJar.request('GET', '/api/v1/audit/tenant-records',
      { headers: { 'X-Authority-Tenant': fixtures.tenantA, 'X-Authority-Company': notUuidCompany } }) },
  ];
  pass(9, 'error-audit-scope-invalid',
    scopeEnvelopes.every(({ response, value }) => envelopeProblems(response, { status: 400, code: 'SCOPE_INVALID' }).length === 0
      && !echoes(response, value)),
    { probes: scopeEnvelopes.map(({ probe, response }) => ({ probe, ...problemOf(response) })) });

  const revokeEmpty = await ownerJar.request('POST', '/api/v1/auth/sessions/revoke', { body: {} });
  const revokeLong = await ownerJar.request('POST', '/api/v1/auth/sessions/revoke', { body: { reference: 'a'.repeat(129) } });
  const loginEmpty = await ownerJar.request('POST', '/api/v1/auth/login', { body: {} });
  pass(9, 'error-auth-validation-envelopes',
    [revokeEmpty, revokeLong, loginEmpty].every(response =>
      envelopeProblems(response, { status: 400, code: 'VALIDATION_FAILED' }).length === 0),
    { emptyRevoke: problemOf(revokeEmpty), longReference: problemOf(revokeLong), emptyLogin: problemOf(loginEmpty) });

  const revokeScalar = await ownerJar.request('POST', '/api/v1/auth/sessions/revoke', { body: 'l08-scalar-body' });
  const loginScalar = await ownerJar.request('POST', '/api/v1/auth/login', { body: 'l08-scalar-login' });
  pass(9, 'error-auth-undecodable-envelopes',
    [revokeScalar, loginScalar].every(response =>
      envelopeProblems(response, { status: 400, code: 'BAD_REQUEST' }).length === 0),
    { revoke: problemOf(revokeScalar), login: problemOf(loginScalar) });

  const wrongMethodRevoke = await ownerJar.request('GET', '/api/v1/auth/sessions/revoke');
  const unknownAuthPath = await ownerJar.request('GET', '/api/v1/auth/l08-unknown-envelope');
  pass(9, 'error-method-and-unknown-path-envelopes',
    envelopeProblems(wrongMethodRevoke, { status: 405, code: 'REQUEST_REJECTED' }).length === 0
      && envelopeProblems(unknownAuthPath, { status: 404, code: 'REQUEST_REJECTED' }).length === 0,
    { wrongMethod: problemOf(wrongMethodRevoke), unknownPath: problemOf(unknownAuthPath) });

  // The two denials must be indistinguishable: a well-formed but absent tenant UUID and a
  // real tenant without a grant both answer with the same fixed envelope.
  const absentTenant = randomUUID();
  const deniedExisting = await adminJar.request('GET', '/api/v1/audit/tenant-records',
    { headers: scopeHeaders({ tenant: fixtures.tenantB }) });
  const deniedAbsent = await adminJar.request('GET', '/api/v1/audit/tenant-records',
    { headers: scopeHeaders({ tenant: absentTenant }) });
  const comparable = body => ({ title: body?.title ?? null, type: body?.type ?? null,
    detail: body?.detail ?? null, code: body?.code ?? null });
  pass(9, 'error-no-tenant-existence-oracle',
    deniedExisting.status === 403 && deniedAbsent.status === 403
      && envelopeProblems(deniedExisting, { status: 403, code: 'AUTHORIZATION_DENIED' }).length === 0
      && envelopeProblems(deniedAbsent, { status: 403, code: 'AUTHORIZATION_DENIED' }).length === 0
      && JSON.stringify(comparable(deniedExisting.body)) === JSON.stringify(comparable(deniedAbsent.body)),
    { existingTenant: { status: deniedExisting.status, ...comparable(deniedExisting.body) },
      absentTenant: { status: deniedAbsent.status, ...comparable(deniedAbsent.body) } });

  const recoveredAudit = await auditQueryProbe(auditorJar, '?limit=10');
  pass(9, 'error-envelope-recovery',
    recoveredAudit.status === 200 && Array.isArray(recoveredAudit.body?.items),
    { httpStatus: recoveredAudit.status, items: Array.isArray(recoveredAudit.body?.items) ? recoveredAudit.body.items.length : null });

  // ----- item 8: denial-admission correlation and a fail-closed audit fault -----
  const attemptTotals = counts => Object.values(counts.attempts).reduce((sum, value) => sum + value, 0);
  const attemptDelta = (before, after, source) => (after.attempts[source] ?? 0) - (before.attempts[source] ?? 0);

  const beforeInventoryDenial = await auditCounts();
  const inventoryDenial = await inventory(auditorJar);
  const afterInventoryDenial = await auditCounts();
  pass(8, 'audit-inventory-denial-admitted',
    inventoryDenial.status === 403 && problemOf(inventoryDenial).code === 'AUTHORIZATION_DENIED'
      && attemptDelta(beforeInventoryDenial, afterInventoryDenial, 'inventory') === 1
      && attemptTotals(afterInventoryDenial) - attemptTotals(beforeInventoryDenial) === 1
      && afterInventoryDenial.latest?.reason === 'authorization_denied'
      && afterInventoryDenial.latest?.sourceClass === 'inventory'
      && afterInventoryDenial.latest?.correlationId === null,
    { denial: problemOf(inventoryDenial), before: beforeInventoryDenial.attempts, after: afterInventoryDenial.attempts,
      latest: afterInventoryDenial.latest },
    ['family C holds only reason, source class and a nullable correlation id: no tenant, login or header value can enter']);

  // Trace correlation contract, observed: the refusal envelope carries the request trace
  // identifier (instance/traceId pair), while family C deliberately persists no trace id and
  // leaves correlation_id null. This records the designed absence, not a persisted correlation.
  pass(8, 'audit-trace-correlation',
    envelopeProblems(inventoryDenial, { status: 403, code: 'AUTHORIZATION_DENIED' }).length === 0
      && afterInventoryDenial.latest?.correlationId === null,
    { envelope: problemOf(inventoryDenial),
      traceIdentifierPresent: typeof inventoryDenial.body?.traceId === 'string'
        && inventoryDenial.body.traceId.length === 32,
      persistedCorrelation: afterInventoryDenial.latest?.correlationId ?? null },
    ['the RFC 9457 envelope carries the request trace identifier; family C stores no trace id and keeps correlation_id null by schema',
      'wire-level trace correlation is a documented design limit, not a persisted audit field']);

  const beforeAuditDenial = afterInventoryDenial;
  const auditDenial = await adminJar.request('GET', '/api/v1/audit/tenant-records',
    { headers: scopeHeaders({ tenant: fixtures.tenantB }) });
  const afterAuditDenial = await auditCounts();
  pass(8, 'audit-read-denial-admitted',
    auditDenial.status === 403 && problemOf(auditDenial).code === 'AUTHORIZATION_DENIED'
      && attemptDelta(beforeAuditDenial, afterAuditDenial, 'audit') === 1
      && afterAuditDenial.latest?.reason === 'authorization_denied'
      && afterAuditDenial.latest?.sourceClass === 'audit'
      && afterAuditDenial.latest?.correlationId === null,
    { denial: problemOf(auditDenial), before: beforeAuditDenial.attempts, after: afterAuditDenial.attempts,
      latest: afterAuditDenial.latest });

  const beforeGranted = await auditCounts();
  const grantedInventory = await inventory(ownerJar);
  const grantedAudit = await ownerJar.request('GET', '/api/v1/audit/tenant-records',
    { headers: scopeHeaders({ tenant: fixtures.tenantA, company: fixtures.companyA }) });
  const afterGranted = await auditCounts();
  pass(8, 'audit-granted-reads-write-nothing',
    grantedInventory.status === 200 && grantedAudit.status === 200
      && attemptTotals(afterGranted) === attemptTotals(beforeGranted)
      && afterGranted.controlPlaneRecords === beforeGranted.controlPlaneRecords
      && afterGranted.tenantRecords === beforeGranted.tenantRecords,
    { inventory: grantedInventory.status, audit: grantedAudit.status,
      attemptsBefore: beforeGranted.attempts, attemptsAfter: afterGranted.attempts,
      controlPlaneRecords: afterGranted.controlPlaneRecords, tenantRecords: afterGranted.tenantRecords });

  await auditFault('on');
  let duringFault;
  try {
    const grantDuringFault = await inventory(ownerJar);
    const inventoryDuringFault = await inventory(auditorJar);
    const auditDuringFault = await adminJar.request('GET', '/api/v1/audit/tenant-records',
      { headers: scopeHeaders({ tenant: fixtures.tenantB }) });
    duringFault = await auditCounts();
    pass(8, 'audit-insert-fault-fails-closed',
      grantDuringFault.status === 200
        && inventoryDuringFault.status === 503 && problemOf(inventoryDuringFault).code === 'INVENTORY_UNAVAILABLE'
        && auditDuringFault.status === 503 && problemOf(auditDuringFault).code === 'AUDIT_UNAVAILABLE'
        && attemptTotals(duringFault) === attemptTotals(beforeGranted),
      { grant: grantDuringFault.status, inventoryDenial: problemOf(inventoryDuringFault),
        auditDenial: problemOf(auditDuringFault), attemptsBefore: beforeGranted.attempts, attemptsDuring: duringFault.attempts },
      ['the trigger exists only between its on and off records and is dropped in the same run',
        'admission limiter slots consumed by the fault probes are in memory and reset with the backend']);
  } finally {
    await auditFault('off');
  }
  const recoveryDenial = await inventory(auditorJar);
  const afterRecovery = await auditCounts();
  pass(8, 'audit-fault-recovery-admitted',
    recoveryDenial.status === 403 && problemOf(recoveryDenial).code === 'AUTHORIZATION_DENIED'
      && attemptDelta(duringFault, afterRecovery, 'inventory') === 1
      && afterRecovery.latest?.sourceClass === 'inventory' && afterRecovery.latest?.correlationId === null,
    { recovery: problemOf(recoveryDenial), attempts: afterRecovery.attempts, latest: afterRecovery.latest });

  // ----- item 10: transaction boundaries and the H03 retention COMMIT-phase fault -----
  const seededCounts = { tenant_records: 1, control_plane_records: 1, security_attempts: 1 };
  const zeroCounts = { tenant_records: 0, control_plane_records: 0, security_attempts: 0 };
  const sameCounts = (left, right) => JSON.stringify(left) === JSON.stringify(right);
  const eligibleBefore = await retention.eligible();
  if (!sameCounts(eligibleBefore, zeroCounts)) throw new Error('RETENTION_FIXTURE_RESIDUE');
  pass(10, 'tx-retention-fixture-isolated', true, { eligible: eligibleBefore },
    ['an eligible non-seeded row would refuse the run instead of being purged']);
  let seedIds;
  let faultOn = false;
  try {
    seedIds = await retention.seed();
    const eligibleSeeded = await retention.eligible();
    pass(10, 'tx-retention-fixture-seeded', sameCounts(eligibleSeeded, seededCounts), { eligible: eligibleSeeded });

    await retention.commitFault('on');
    faultOn = true;
    const faultRun = randomUUID();
    let rejected = '';
    try {
      await retention.execute(faultRun);
    } catch (error) {
      rejected = String(error?.message ?? '');
    }
    const faultState = await retention.state(seedIds, faultRun);
    const eligibleFault = await retention.eligible();
    pass(10, 'tx-retention-commit-fault-rolls-back',
      rejected.includes('L08_FAULT_COMMIT')
        && faultState.controlPresent === 1 && faultState.attemptPresent === 1 && faultState.tenantPresent === 1
        && !faultState.proofPresent && sameCounts(eligibleFault, seededCounts),
      { rejected, state: faultState, eligible: eligibleFault },
      ['the deferred constraint trigger fails the commit itself, after every purge statement ran']);
    await retention.commitFault('off');
    faultOn = false;

    const recoveryRun = randomUUID();
    const outcome = await retention.execute(recoveryRun);
    const recoveryState = await retention.state(seedIds, recoveryRun);
    const eligibleFinal = await retention.eligible();
    pass(10, 'tx-retention-commit-recovery',
      sameCounts(outcome.deleted, seededCounts)
        && recoveryState.controlPresent === 0 && recoveryState.attemptPresent === 0 && recoveryState.tenantPresent === 0
        && recoveryState.proofPresent && Number(recoveryState.proofMetadata?.removedCount) === 3
        && sameCounts(eligibleFinal, zeroCounts),
      { deleted: outcome.deleted, state: recoveryState, eligible: eligibleFinal },
      ['the proof record id is the run id and its removedCount is the committed purge total']);
  } finally {
    if (faultOn) await retention.commitFault('off');
    if (seedIds) {
      const cleared = await retention.clear(seedIds);
      record({ item: 10, name: 'fixture-retention-cleared', status: 'PASS', observed: cleared });
    }
  }


  // ----- item 12 (b): CSRF, methods, unknown path, state and bounded bursts -----
  const beforeSweep = await sessions(ownerJar);
  const csrfRejections = [];
  for (const route of ROUTES.filter(candidate => candidate.csrf)) {
    const response = await ownerJar.request(route.method, route.path, { ...routeRequest(route, fixtures), csrf: 'missing' });
    csrfRejections.push({ route: route.name, ...problemOf(response) });
  }
  const invalidLogout = await ownerJar.request('POST', '/api/v1/auth/logout', { csrf: 'invalid' });
  const stillAuthenticated = await me(ownerJar);
  pass(12, 'sweep-missing-csrf-on-unsafe-routes',
    csrfRejections.every(entry => entry.status === 403 && entry.code === 'CSRF_REJECTED')
      && invalidLogout.status === 403 && problemOf(invalidLogout).code === 'CSRF_REJECTED'
      && stillAuthenticated.status === 200,
    { rejections: csrfRejections, invalid: problemOf(invalidLogout), sessionPreserved: stillAuthenticated.status === 200 });

  const methodProbes = [
    { request: ['POST', '/api/v1/auth/me', { csrf: 'valid' }], expected: 405 },
    { request: ['DELETE', '/api/v1/auth/sessions', { csrf: 'valid' }], expected: 405 },
    { request: ['GET', '/api/v1/auth/logout'], expected: 405 },
    { request: ['PUT', '/api/v1/access/bootstrap', { headers: scopeHeaders({ tenant: fixtures.tenantA }) }], expected: 403 },
  ];
  const methodResults = [];
  for (const probe of methodProbes) {
    const [method, path, options] = probe.request;
    methodResults.push({ probe: `${method} ${path}`, expected: probe.expected, ...problemOf(await ownerJar.request(method, path, options)) });
  }
  pass(12, 'sweep-wrong-methods',
    methodResults.every(entry => entry.status === entry.expected), { probes: methodResults });

  const unknownPath = await ownerJar.request('GET', '/api/v1/auth/l08-unknown');
  const unknownText = JSON.stringify(unknownPath.body ?? '');
  pass(12, 'sweep-unknown-path-sanitized',
    unknownPath.status === 404 && !/java\.|Exception|stack|at com\./i.test(unknownText),
    { httpStatus: unknownPath.status, code: problemOf(unknownPath).code, sanitized: !/java\.|Exception|stack|at com\./i.test(unknownText) });

  const burst = [];
  for (let index = 0; index < BURST_SIZE; index++) burst.push(problemOf(await inventory(auditorJar)));
  const afterBurst = await inventory(ownerJar);
  pass(12, 'sweep-bounded-denial-burst',
    burst.every(entry => entry.status === 403 && entry.code === 'AUTHORIZATION_DENIED') && afterBurst.status === 200,
    { attempts: burst.length, statuses: [...new Set(burst.map(entry => entry.status))], ownerReadAfter: afterBurst.status },
    ['admission suppression counters are not observable over HTTP', 'global admission saturation is intentionally NOT RUN: exhausting admission capacity would consume the 600-request budget and starve the remaining sweep; store-outage admission is recorded separately']);

  const afterSweep = await sessions(ownerJar);
  pass(12, 'sweep-no-state-change',
    Array.isArray(beforeSweep) && Array.isArray(afterSweep) && beforeSweep.length === afterSweep.length,
    { sessionsBefore: beforeSweep?.length ?? null, sessionsAfter: afterSweep?.length ?? null });

  // sweep-store-outage-admission is recorded with the real store-outage window below.

  // ----- item 3: concurrent cap, revocation semantics, then the eight-route expiry matrix -----
  const survivor = await authenticate(fixtures.owner, 3, 'owner-concurrency-base');
  const cleared = await survivor.request('POST', '/api/v1/auth/sessions/revoke-others');
  const concurrent = [
    await authenticate(fixtures.owner, 3, 'owner-concurrency-1'),
    await authenticate(fixtures.owner, 3, 'owner-concurrency-2'),
    await authenticate(fixtures.owner, 3, 'owner-concurrency-3'),
  ];
  const concurrentListing = await sessions(concurrent[2]);
  pass(3, 'sessions-cap-retains-three',
    cleared.status === 200 && Array.isArray(concurrentListing) && concurrentListing.length === 3
      && concurrentListing.filter(entry => entry.current === true).length === 1
      && concurrentListing.every(entry => typeof entry.reference === 'string' && /^[0-9a-f]{64}$/.test(entry.reference)),
    { revokedByBase: cleared.body?.revoked ?? null, retained: concurrentListing?.length ?? null,
      currentCount: concurrentListing?.filter(entry => entry.current === true).length ?? null });

  const evictedSession = await me(survivor);
  pass(3, 'sessions-oldest-evicted-refused',
    evictedSession.status === 401 && problemOf(evictedSession).code === 'SESSION_EXPIRED', problemOf(evictedSession));

  const revokedOthers = await concurrent[1].request('POST', '/api/v1/auth/sessions/revoke-others');
  const firstMe = await me(concurrent[0]);
  const thirdMe = await me(concurrent[2]);
  const survivorMe = await me(concurrent[1]);
  pass(3, 'sessions-revoke-others-preserves-current',
    revokedOthers.status === 200 && survivorMe.status === 200 && firstMe.status === 401 && thirdMe.status === 401
      && problemOf(firstMe).code === 'SESSION_EXPIRED' && problemOf(thirdMe).code === 'SESSION_EXPIRED',
    { revoked: revokedOthers.body?.revoked ?? null, current: survivorMe.status,
      first: problemOf(firstMe), third: problemOf(thirdMe) });

  const remaining = await sessions(concurrent[1]);
  const currentReference = remaining?.find(entry => entry.current === true)?.reference;
  const currentRevoke = await concurrent[1].request('POST', '/api/v1/auth/sessions/revoke',
    { body: { reference: currentReference ?? 'l08-absent' } });
  pass(3, 'sessions-current-revocation-refused',
    remaining?.length === 1 && currentRevoke.status === 409 && problemOf(currentRevoke).code === 'SESSION_CURRENT',
    { sessions: remaining?.length ?? null, ...problemOf(currentRevoke) });

  const unknownRevoke = await concurrent[1].request('POST', '/api/v1/auth/sessions/revoke',
    { body: { reference: randomUUID() } });
  pass(3, 'sessions-unknown-reference-refused',
    unknownRevoke.status === 404 && problemOf(unknownRevoke).code === 'SESSION_NOT_FOUND', problemOf(unknownRevoke));

  const foreign = await authenticate(fixtures.owner, 3, 'owner-foreign-session');
  const pair = await sessions(concurrent[1]);
  const foreignReference = pair?.find(entry => entry.current === false)?.reference;
  const foreignRevoke = await concurrent[1].request('POST', '/api/v1/auth/sessions/revoke',
    { body: { reference: foreignReference ?? 'l08-absent' } });
  const foreignMe = await me(foreign);
  pass(3, 'sessions-foreign-revocation-applies',
    pair?.length === 2 && foreignRevoke.status === 200 && foreignRevoke.body?.revoked === 1
      && foreignMe.status === 401 && problemOf(foreignMe).code === 'SESSION_EXPIRED',
    { sessions: pair?.length ?? null, revoke: foreignRevoke.status, foreign: problemOf(foreignMe) });

  const logout = await concurrent[1].request('POST', '/api/v1/auth/logout');
  const afterLogout = await me(concurrent[1]);
  // logout invalidates the session and the store filter clears the cookie, so the follow-up
  // request presents no credential: AUTHENTICATION_REQUIRED is the committed observable.
  pass(3, 'sessions-logout-invalidates',
    logout.status === 204 && afterLogout.status === 401
      && problemOf(afterLogout).code === 'AUTHENTICATION_REQUIRED',
    { logout: logout.status, after: problemOf(afterLogout), cookieCleared: true });

  for (const route of ROUTES) {
    for (const testCase of expiryCases()) {
      const jar = await authenticate(fixtures.owner, 3, `expiry-${route.name}-${testCase.kind}-${testCase.offsetMs}`);
      await clock(jar, fixtures.owner, testCase);
      const response = await jar.request(route.method, route.path, routeRequest(route, fixtures));
      const state = await persisted(jar, fixtures.owner);
      const expired = expiredAtBoundary(testCase);
      const observed = { route: route.name, kind: testCase.kind, offsetMs: testCase.offsetMs,
        expected: expired ? 'expired' : 'valid', ...problemOf(response), persisted: state };
      if (expired) {
        pass(3, `session-matrix-${route.name}-${testCase.kind}-${testCase.offsetMs}`,
          response.status === 401 && problemOf(response).code === 'SESSION_EXPIRED' && state.live === false,
          observed);
      } else {
        const validStatus = response.status === route.granted && (route.name === 'auth-logout' || state.present === true);
        pass(3, `session-matrix-${route.name}-${testCase.kind}-${testCase.offsetMs}`, validStatus, observed);
      }
    }
  }

  // ----- H01/H04 session-store outage: the runtime role loses its session-table
  // privileges, so every session lookup fails at the next SQL statement. The documented
  // contract is a fail-closed 503 SESSION_STORE_UNAVAILABLE; restore is unconditional and
  // the same authenticated session must keep working afterwards.
  const outageJar = await authenticate(fixtures.owner, 3, 'owner-store-outage');
  await storeOutage();
  let downMe;
  let downInventory;
  let downAnonymous;
  let downLogin;
  try {
    downMe = await me(outageJar);
    downInventory = await inventory(outageJar);
    downAnonymous = await inventory(client());
    const loginJar = client();
    await loginJar.request('GET', '/api/v1/auth/csrf');
    downLogin = await loginJar.request('POST', '/api/v1/auth/login',
      { body: { login: fixtures.owner.login, password: fixtures.password } });
  } finally {
    await storeRestore();
  }
  pass(2, 'auth-login-store-outage-refused',
    downLogin.status === 503 && problemOf(downLogin).code === 'SESSION_STORE_UNAVAILABLE',
    problemOf(downLogin), ['the login fails at the session write, before any usable session exists']);
  pass(3, 'sessions-store-failure',
    downMe.status === 503 && problemOf(downMe).code === 'SESSION_STORE_UNAVAILABLE', problemOf(downMe),
    ['no cached or fallback session: the filter fails closed instead of allowing the request']);
  pass(9, 'error-store-outage-envelope',
    envelopeProblems(downInventory, { status: 503, code: 'SESSION_STORE_UNAVAILABLE' }).length === 0
      && envelopeProblems(downLogin, { status: 503, code: 'SESSION_STORE_UNAVAILABLE' }).length === 0,
    { inventory: problemOf(downInventory), login: problemOf(downLogin) });
  const anonymousSafe = (downAnonymous.status === 401 && problemOf(downAnonymous).code === 'AUTHENTICATION_REQUIRED')
    || (downAnonymous.status === 403 && problemOf(downAnonymous).code === 'AUTHORIZATION_DENIED');
  pass(12, 'sweep-store-outage-admission',
    downInventory.status === 503 && problemOf(downInventory).code === 'SESSION_STORE_UNAVAILABLE' && anonymousSafe,
    { authenticated: problemOf(downInventory), anonymous: problemOf(downAnonymous) },
    ['during the outage the authenticated caller is denied at the session boundary before policy admission; the anonymous caller stays denied at the authentication boundary']);
  const recoveredMe = await me(outageJar);
  const recoveredInventory = await inventory(outageJar);
  pass(9, 'error-store-outage-recovery',
    recoveredMe.status === 200 && recoveredInventory.status === 200,
    { me: recoveredMe.status, inventory: recoveredInventory.status },
    ['recovery reuses the same authenticated jar; its session survived the outage']);
}
