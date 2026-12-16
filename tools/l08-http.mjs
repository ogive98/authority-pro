import { spawn, spawnSync } from 'node:child_process';
import { createHash, randomUUID } from 'node:crypto';
import {
  copyFileSync, existsSync, lstatSync, mkdirSync, readFileSync, readdirSync, rmSync, statSync, writeFileSync,
} from 'node:fs';
import { freemem } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { setTimeout as delay } from 'node:timers/promises';
import { crc32 } from 'node:zlib';
import pg from 'pg';
import { accessLocalEnvironment, protectedContainerSnapshot } from './local-environment.mjs';
import { retentionTransaction, RETENTION_DAYS } from './audit-retention.mjs';
import { sanitizedEnvironment, validateRelease } from './local-data.mjs';
import { classifyCluster, classifyTarget, guardMemory, requireFreshArtifact, validateDatabaseName } from './l07-ui.mjs';
import { COPY_DATABASE, COPY_EVIDENCE_DIRECTORY, COPY_MARKER_PATTERN, copyAuthorization, verifyLiveCopyMarker } from './copy-target.mjs';
import { portIsFree, stopChild } from './dev-up.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
export const DATABASE = 'authority_pro_l07_ui_test';
const baseUrl = 'http://127.0.0.1:8080';
const jarPath = 'backend/target/authority-pro-backend-0.0.1-SNAPSHOT.jar';
const jdkPath = 'tmp/l02/tooling/jdk-21.0.13+9';
const migrationPath = 'backend/src/main/resources/db/migration';
const roles = { admin: 'authority_pro_operator', owner: 'authority_pro_migrator', runtime: 'authority_pro_runtime' };
const actorNames = ['owner', 'auditor', 'admin', 'noGrant', 'disabled', 'disabledMembership', 'staleRole'];
const deltaAllowlist = new Set(['tools/l08-http.mjs', 'tools/l08-http.test.mjs', 'tools/l08-http-matrix.mjs',
  'tools/l08-http-matrix.test.mjs', 'package.json',
  'docs/15-FOUNDATION-9.5/phase-3/02-L08-ACTIVATION-PROTOCOL.md']);
export const FAULT_SCHEMA = 'l08_audit_fault';
export const FAULT_TRIGGER = 'l08_audit_insert_fault';
export const COMMIT_FAULT_SCHEMA = 'l08_commit_fault';
export const COMMIT_FAULT_TRIGGER = 'l08_commit_insert_fault';
// Mirrors LoginThrottle.MAX_FAILURES; the loopback literal mirrors the backend's
// request.getRemoteAddr() for the fixed 127.0.0.1 base URL.
export const THROTTLE_SOURCE = '127.0.0.1';
export const THROTTLE_LIMIT = 5;
const FAULT_SCHEMAS = [FAULT_SCHEMA, COMMIT_FAULT_SCHEMA];
const FAULT_TRIGGERS = [FAULT_TRIGGER, COMMIT_FAULT_TRIGGER];
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const hash = value => createHash('sha256').update(value).digest('hex');
const refuse = code => { throw new Error(code); };
const demand = (condition, code) => { if (!condition) refuse(code); };

export function parseArguments(args, evidenceDirectory = COPY_EVIDENCE_DIRECTORY) {
  demand(args.length === 5 || args.length === 6, 'COMMAND_INVALID');
  const [command, dbFlag, database, phaseFlag, phaseA, confirm] = args;
  demand(['plan', 'run'].includes(command) && dbFlag === '--database' && phaseFlag === '--phase-a', 'COMMAND_INVALID');
  if (database === COPY_DATABASE) copyAuthorization(COPY_DATABASE, evidenceDirectory);
  else validateDatabaseName(database);
  demand(/^run-\d{8}T\d{6}Z$/.test(phaseA), 'PHASE_A_INVALID');
  demand(command === 'run' ? confirm === '--confirm-disposable' : confirm === undefined, 'EXPLICIT_CONFIRMATION_REQUIRED');
  return { command, database, phaseA };
}

export function connectionOptions(database, role, password, evidenceDirectory = COPY_EVIDENCE_DIRECTORY) {
  validateDatabaseName(database, database === COPY_DATABASE, evidenceDirectory);
  demand(Object.values(roles).includes(role), 'DATABASE_ROLE_INVALID');
  return { host: '127.0.0.1', port: 5434, database, user: role, password, ssl: false,
    application_name: 'authority-pro-l08-http', connectionTimeoutMillis: 5000, query_timeout: 15000,
    options: '-c statement_timeout=15000 -c lock_timeout=2000 -c idle_in_transaction_session_timeout=20000'
      + ' -c search_path=pg_catalog -c row_security=on'
      + (role === roles.admin ? ' -c default_transaction_read_only=on' : '') };
}

export function validateEnvironment(environment, execArgs = process.execArgv) {
  demand(!execArgs.some(arg => /^--(?:use-env-proxy|require|import|loader|experimental-loader)(?:=|$)/.test(arg)
    || arg === '-r'), 'NODE_RUNTIME_OVERRIDE_REFUSED');
  demand(!Object.keys(environment).some(key =>
    /^(AUTHORITY_PRO_|SPRING_|SERVER_|MANAGEMENT_|PG|FLYWAY_|JDBC_|HIKARI_|DATABASE_|DB_|COMPOSE_)/i.test(key)
      || /^(JAVA_TOOL_OPTIONS|JDK_JAVA_OPTIONS|_JAVA_OPTIONS|JAVA_OPTS|CLASSPATH|NODE_OPTIONS|NODE_PATH|NODE_USE_ENV_PROXY|HTTP_PROXY|HTTPS_PROXY|ALL_PROXY)$/i.test(key)), 
  'ENVIRONMENT_OVERRIDE_REFUSED');
}

export function validatePhaseA(header, items, evidenceDirectory = COPY_EVIDENCE_DIRECTORY) {
  demand(header?.version === 1 && header?.kind === 'l08-increment1-inputs', 'PHASE_A_HEADER_INVALID');
  const database = header.target?.database;
  const copy = database === COPY_DATABASE;
  validateDatabaseName(database, copy, evidenceDirectory);
  demand(header.target.container === 'authority-pro-postgres' && /^[0-9a-f]{64}$/.test(header.target.containerId), 'PHASE_A_TARGET_INVALID');
  demand(/^[0-9a-f]{64}$/.test(header.artifacts?.backendJar?.sha256), 'PHASE_A_ARTIFACT_INVALID');
  const migration = items?.items?.['14'];
  demand(migration?.status === 'PASS' && migration.values?.database === database
    && migration.values.appliedMigrations === 10 && migration.values.newMigrations === 0
    && (copy ? COPY_MARKER_PATTERN : /^l07-ui-[0-9a-f-]{36}$/).test(migration.values.marker), 'PHASE_A_MIGRATIONS_INVALID');
  return migration.values.marker;
}

export function flywayChecksum(source) {
  let checksum = 0;
  for (const line of source.replace(/^\uFEFF/, '').split(/\r\n|\n|\r/)) checksum = crc32(Buffer.from(line), checksum);
  return checksum | 0;
}

export function clockValues(now, testCase) {
  demand(Number.isSafeInteger(now) && now > 28800000, 'CLOCK_INVALID');
  demand(['idle', 'absolute'].includes(testCase?.kind) && [-5000, 0, 5000].includes(testCase.offsetMs), 'CLOCK_CASE_INVALID');
  const creationTime = testCase.kind === 'absolute' ? now - 28800000 - testCase.offsetMs : now - 3600000;
  const lastAccessTime = testCase.kind === 'idle' ? now - 1800000 - testCase.offsetMs : now - 1000;
  return { referenceTime: now, creationTime, lastAccessTime, expiryTime: lastAccessTime + 1800000,
    maxInactiveInterval: 1800, boundaryTime: testCase.kind === 'absolute' ? creationTime + 28800000 : lastAccessTime + 1800000 };
}

export function sessionIdentifier(cookie) {
  demand(typeof cookie === 'string' && cookie.length < 128, 'SESSION_COOKIE_INVALID');
  const id = Buffer.from(cookie, 'base64').toString('utf8');
  demand(uuid.test(id), 'SESSION_COOKIE_INVALID');
  return id;
}

export function validateEvidence(value, secrets = []) {
  function walk(node) {
    if (Array.isArray(node)) { node.forEach(walk); return; }
    if (node && typeof node === 'object') {
      for (const [key, child] of Object.entries(node)) {
        demand(!/^(password|password_hash|cookie|set-cookie|authorization|session_?id|session_?primary_?id|reference|attribute_bytes|token|secret)$/i.test(key), 'EVIDENCE_SECRET_REFUSED');
        walk(child);
      }
    }
  }
  walk(value);
  const text = JSON.stringify(value);
  demand(!secrets.some(secret => typeof secret === 'string' && secret.length >= 8 && text.includes(secret)), 'EVIDENCE_SECRET_REFUSED');
  demand(!/\$2[aby]\$1[2-4]\$|Bearer\s|AUTHORITY_PRO_SESSION=|XSRF-TOKEN=/i.test(text), 'EVIDENCE_SECRET_REFUSED');
  return text;
}

// The five former named NOT RUN subchecks are closed by reference or by an observable
// contract. Pooled JDBC reuse and rollback scope clearing stay the L05 qualification: only a
// completed L05 run that recorded both checks and kept the main database unchanged is
// accepted, newest first by createdAt.
export const L05_POOL_CHECKS = Object.freeze(['pool_reuse_has_no_tenant_context', 'rollback_clears_tenant_context']);

export function selectL05PoolEvidence(runs, database = 'authority_pro_l05_identity_test') {
  const eligible = (Array.isArray(runs) ? runs : [])
    .filter(entry => entry?.value?.database === database
      && Array.isArray(entry.value.checks)
      && L05_POOL_CHECKS.every(name => entry.value.checks.includes(name))
      && entry.value.mainDatabaseUnchanged === true)
    .sort((left, right) => String(right.value.createdAt ?? '').localeCompare(String(left.value.createdAt ?? '')));
  return eligible[0] ?? null;
}

export function validatePackagedReceipt(receipt, digest) {
  demand(/^[0-9a-f]{64}\r?\n?$/.test(String(receipt ?? ''))
    && String(receipt).trim() === digest, 'PACKAGED_RECEIPT_DRIFT');
}

export function ownedStopVerdict(stops, portFree) {
  const entries = (Array.isArray(stops) ? stops : []).map(entry => ({
    status: entry?.status ?? null, exitCode: entry?.exitCode ?? null,
    signalCode: entry?.signalCode ?? null, portFree: entry?.portFree === true,
  }));
  return {
    pass: entries.length > 0 && portFree === true
      && entries.every(entry => ['stopped', 'forced', 'already-exited'].includes(entry.status)),
    observed: { stops: entries, finalPortFree: portFree === true },
  };
}

export function createClient({ fetchImpl = fetch, signal, secrets = [], budget = { count: 0, maximum: 600 }, forgedSession } = {}) {
  demand(forgedSession === undefined || (typeof forgedSession === 'string' && forgedSession.length > 0 && forgedSession.length < 256),
    'SESSION_COOKIE_INVALID');
  const cookies = new Map();
  let lastSessionCookie;
  return {
    cookie: name => cookies.get(name),
    lastSessionCookie: () => lastSessionCookie,
    async request(method, path, options = {}) {
      demand(['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'OPTIONS', 'HEAD'].includes(method), 'HTTP_METHOD_INVALID');
      demand(/^\/(?:api\/v1\/|actuator\/health\/)[A-Za-z0-9/_?=&.-]*$/.test(path) && !path.includes('..'), 'HTTP_PATH_INVALID');
      demand(++budget.count <= budget.maximum, 'HTTP_BUDGET_EXCEEDED');
      const headers = new Headers(options.headers);
      for (const key of ['host', 'cookie', 'authorization', 'x-xsrf-token']) demand(!headers.has(key), 'HTTP_HEADER_OVERRIDE_REFUSED');
      // A client-supplied session identifier is presented until login issues its own; the
      // fixating identifier itself is never stored or recorded.
      const stored = [...cookies].map(([name, value]) => `${name}=${value}`).join('; ');
      const cookieHeader = !cookies.has('AUTHORITY_PRO_SESSION') && forgedSession
        ? [stored, `AUTHORITY_PRO_SESSION=${forgedSession}`].filter(Boolean).join('; ')
        : stored;
      if (cookieHeader) headers.set('Cookie', cookieHeader);
      const csrf = options.csrf ?? 'valid';
      demand(['valid', 'missing', 'invalid'].includes(csrf), 'HTTP_CSRF_OPTION_INVALID');
      if (csrf !== 'missing' && !['GET', 'HEAD', 'OPTIONS'].includes(method)) {
        const token = csrf === 'invalid' ? 'l08-invalid-csrf' : cookies.get('XSRF-TOKEN');
        if (token) headers.set('X-XSRF-TOKEN', decodeURIComponent(token));
      }
      if (options.body !== undefined) headers.set('Content-Type', 'application/json');
      const signals = [AbortSignal.timeout(10000), ...(signal ? [signal] : [])];
      let response;
      try {
        response = await fetchImpl(`${baseUrl}${path}`, { method, headers, redirect: 'error', signal: AbortSignal.any(signals),
          body: options.body === undefined ? undefined : JSON.stringify(options.body) });
      } catch { refuse('HTTP_TRANSPORT_FAILED'); }
      const cookieMetadata = [];
      for (const line of response.headers.getSetCookie()) {
        const [pair, ...attributes] = line.split(';').map(part => part.trim());
        const separator = pair.indexOf('=');
        const name = pair.slice(0, separator);
        const value = pair.slice(separator + 1);
        demand(['AUTHORITY_PRO_SESSION', 'XSRF-TOKEN'].includes(name) && separator > 0, 'HTTP_COOKIE_UNEXPECTED');
        if (value) {
          secrets.push(value, decodeURIComponent(value));
          if (name === 'AUTHORITY_PRO_SESSION') secrets.push(sessionIdentifier(value));
        }
        if (!value || attributes.some(attribute => /^max-age=0$/i.test(attribute))) cookies.delete(name);
        else {
          cookies.set(name, value);
          if (name === 'AUTHORITY_PRO_SESSION') lastSessionCookie = value;
        }
        cookieMetadata.push({ name, httpOnly: attributes.some(attribute => /^httponly$/i.test(attribute)),
          secure: attributes.some(attribute => /^secure$/i.test(attribute)),
          sameSite: attributes.find(attribute => /^samesite=/i.test(attribute))?.split('=')[1] ?? null,
          path: attributes.find(attribute => /^path=/i.test(attribute))?.split('=')[1] ?? null });
      }
      const chunks = [];
      let bytes = 0;
      if (response.body) {
        for await (const chunk of response.body) {
          bytes += chunk.byteLength;
          demand(bytes <= 1024 * 1024, 'HTTP_BODY_TOO_LARGE');
          chunks.push(chunk);
        }
      }
      let body = null;
      const text = Buffer.concat(chunks).toString('utf8');
      if (text) {
        try { body = JSON.parse(text); } catch { refuse('HTTP_BODY_NOT_JSON'); }
      }
      return { status: response.status, body, headers: response.headers, cookies: cookieMetadata };
    },
  };
}

export function validateQuietTarget(sessionCount, foreignConnectionCount, throttleCount) {
  demand(sessionCount === 0, 'PREEXISTING_SESSIONS_REFUSED');
  demand(foreignConnectionCount === 0, 'CONCURRENT_DATABASE_CLIENT_REFUSED');
  demand(throttleCount === 0, 'PREEXISTING_THROTTLE_REFUSED');
}

export function validateFaultResidue(schemaCount, triggerCount) {
  demand(schemaCount === 0 && triggerCount === 0, 'AUDIT_FAULT_RESIDUE');
}

export function validateRetentionCounts(counts, expected, code) {
  for (const table of ['tenant_records', 'control_plane_records', 'security_attempts']) {
    demand(Number(counts?.[table]) === expected[table], code);
  }
}

export function retentionDeleted(rows) {
  const deleted = { tenant_records: null, control_plane_records: null, security_attempts: null };
  for (const row of Array.isArray(rows) ? rows : []) {
    const table = String(row?.table_name);
    if (Object.hasOwn(deleted, table)) deleted[table] = Number(row.removed);
  }
  demand(Object.values(deleted).every(value => Number.isSafeInteger(value) && value >= 0), 'RETENTION_RESULT_INVALID');
  return deleted;
}

export function recordCheck(check, checks, write) {
  demand([1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12].includes(check.item) && ['PASS', 'FAIL', 'NOT RUN'].includes(check.status), 'CHECK_RECORD_INVALID');
  checks.push(check);
  write(`check-${String(checks.length).padStart(4, '0')}.json`, { ...check, recordedAt: new Date().toISOString() });
  if (check.status === 'FAIL') refuse('CHECK_FAILED');
}

export function summarizeItems(checks) {
  return Object.fromEntries(Array.from({ length: 14 }, (_, i) => {
    const item = i + 1;
    const rows = checks.filter(check => check.item === item);
    return [item, { status: item === 11 ? 'ABSENT' : rows.some(row => row.status === 'FAIL') ? 'FAIL' : 'NOT RUN',
      passedChecks: rows.filter(row => row.status === 'PASS').length,
      scope: item === 11 ? 'EXCLUDED (D2)' : 'HTTP subchecks only; full protocol item acceptance not asserted' }];
  }));
}

function runText(command, args) {
  const result = spawnSync(command, args, { cwd: root, env: sanitizedEnvironment(process.env),
    encoding: 'utf8', windowsHide: true, timeout: 30000, maxBuffer: 4 * 1024 * 1024 });
  demand(!result.error && result.status === 0, 'LOCAL_COMMAND_FAILED');
  return result.stdout.trim();
}

function tree(path) {
  demand(!lstatSync(path).isSymbolicLink(), 'INPUT_SYMLINK_REFUSED');
  return statSync(path).isDirectory() ? readdirSync(path).sort().flatMap(name => tree(join(path, name))) : [path];
}

function freezeInputs() {
  const head = runText('git', ['rev-parse', 'HEAD']);
  demand(runText('git', ['branch', '--show-current']) === 'main', 'BRANCH_INVALID');
  const changed = runText('git', ['diff', '--name-only', 'HEAD', '-z']).split('\0').filter(Boolean);
  const untracked = runText('git', ['ls-files', '--others', '--exclude-standard', '-z']).split('\0').filter(Boolean);
  demand([...changed, ...untracked].every(path => deltaAllowlist.has(path)), 'UNREVIEWED_DELTA_REFUSED');
  const sources = runText('git', ['ls-files', '-z']).split('\0').filter(Boolean);
  const inputs = [...new Set([...sources, ...untracked, jarPath, `${jdkPath}/release`])].sort();
  const hashes = {};
  for (const path of inputs) {
    demand(existsSync(join(root, path)) && !lstatSync(join(root, path)).isSymbolicLink(), 'INPUT_MISSING');
    hashes[path] = hash(readFileSync(join(root, path)));
  }
  const classFile = join(root, 'backend/target/classes/com/authoritypro/platform/AuthorityProApplication.class');
  const newest = Math.max(...tree(join(root, 'backend/src/main')).map(path => statSync(path).mtimeMs), statSync(join(root, 'backend/pom.xml')).mtimeMs);
  requireFreshArtifact(existsSync(classFile) ? statSync(classFile).mtimeMs : NaN, newest, 'backend build');
  validateRelease(readFileSync(join(root, `${jdkPath}/release`), 'utf8'));
  return { head, branch: 'main', delta: [...changed, ...untracked].sort(), hashes,
    versions: { node: process.version, jdk: 'Temurin 21.0.13+9', maven: '3.9.16 (wrapper pin)',
      npm: process.env.npm_config_user_agent?.split(' ')[0] ?? 'NOT OBSERVED: direct Node invocation' } };
}

function dockerState() {
  return JSON.parse(runText('docker', ['container', 'inspect', '--format',
    '{"id":{{json .Id}},"running":{{json .State.Running}},"health":{{json .State.Health.Status}},"startedAt":{{json .State.StartedAt}},"restarts":{{.RestartCount}}}', 'authority-pro-postgres']));
}

function decryptOperator() {
  const encrypted = readFileSync(join(root, 'tmp/l07-ui/operator.dpapi'));
  const script = 'Add-Type -AssemblyName System.Security; try { $b=[Convert]::FromBase64String([Console]::In.ReadToEnd()); $v=[System.Security.Cryptography.ProtectedData]::Unprotect($b,$null,[System.Security.Cryptography.DataProtectionScope]::CurrentUser); [Console]::Out.Write([Convert]::ToBase64String($v)) } catch { exit 1 }';
  const result = spawnSync('powershell.exe', ['-NoLogo', '-NoProfile', '-NonInteractive', '-Command', script],
    { input: encrypted.toString('base64'), encoding: 'utf8', windowsHide: true, timeout: 30000 });
  demand(!result.error && result.status === 0, 'DPAPI_FAILED');
  const password = Buffer.from(result.stdout.trim(), 'base64').toString('utf8');
  demand(/^[A-Za-z0-9_-]{32,256}$/.test(password), 'OPERATOR_CREDENTIAL_INVALID');
  return password;
}

export async function transaction(connection, work) {
  await connection.query('BEGIN');
  try {
    const result = await work(connection);
    await connection.query('COMMIT');
    return result;
  } catch (error) {
    await connection.query('ROLLBACK');
    throw error;
  }
}

async function context(connection, user, tenant) {
  await connection.query("SELECT set_config('app.user_id',$1,true), set_config('app.tenant_id',$2,true)", [user, tenant]);
}

function fixturesFor(runId) {
  const fixtures = Object.fromEntries(actorNames.map((name, index) => [name,
    { id: randomUUID(), login: `l08-${runId.slice(0, 8)}-${index}` }]));
  for (const name of ['tenantA', 'tenantB', 'companyA', 'companyA2', 'companyB', 'companyB2', 'siteA']) fixtures[name] = randomUUID();
  return fixtures;
}

export async function seedFixtures(connection, fixtures) {
  await transaction(connection, async () => {
    const operator = await connection.query("SELECT user_id::text AS id FROM identity.users WHERE login_normalized='l07-ui-operator' AND status='active'");
    demand(operator.rowCount === 1, 'OPERATOR_MISSING');
    for (const name of actorNames) {
      const actor = fixtures[name];
      await connection.query('INSERT INTO identity.users(user_id,login_normalized,display_name,status) VALUES($1,$2,$3,$4)',
        [actor.id, actor.login, `L08 ${name}`, name === 'disabled' ? 'disabled' : 'active']);
      const result = await connection.query('INSERT INTO identity.password_credentials(user_id,password_hash,scheme) '
        + 'SELECT $1,password_hash,scheme FROM identity.password_credentials WHERE user_id=$2', [actor.id, operator.rows[0].id]);
      demand(result.rowCount === 1, 'FIXTURE_CREDENTIAL_MISSING');
    }
    for (const suffix of ['A', 'B']) {
      const tenant = fixtures[`tenant${suffix}`];
      await context(connection, fixtures.owner.id, tenant);
      await connection.query('INSERT INTO tenancy.tenants(tenant_id,name) VALUES($1,$2)', [tenant, `L08 tenant ${suffix}`]);
      for (const company of [fixtures[`company${suffix}`], fixtures[`company${suffix}2`]]) {
        await connection.query('INSERT INTO tenancy.companies(tenant_id,company_id,name) VALUES($1,$2,$3)', [tenant, company, `L08 company ${suffix}`]);
      }
    }
    await context(connection, fixtures.owner.id, fixtures.tenantA);
    await connection.query("INSERT INTO tenancy.sites(tenant_id,company_id,site_id,name) VALUES($1,$2,$3,'L08 site')", [fixtures.tenantA, fixtures.companyA, fixtures.siteA]);
    for (const name of actorNames.filter(name => !['disabled', 'noGrant'].includes(name))) {
      const actor = fixtures[name];
      for (const suffix of name === 'owner' ? ['A', 'B'] : ['A']) {
        const tenant = fixtures[`tenant${suffix}`];
        await context(connection, actor.id, tenant);
        await connection.query('INSERT INTO tenancy.memberships(user_id,tenant_id,active) VALUES($1,$2,$3)', [actor.id, tenant, name !== 'disabledMembership']);
        await connection.query('INSERT INTO access.membership_roles(user_id,tenant_id,role_code,company_id,authorization_revision) VALUES($1,$2,$3,$4,$5)',
          [actor.id, tenant, name === 'auditor' ? 'TENANT_AUDITOR' : name === 'admin' ? 'TENANT_ADMIN' : 'TENANT_OWNER',
            name === 'auditor' ? null : fixtures[`company${suffix}`], name === 'staleRole' ? 2 : 1]);
      }
    }
  });
}

export function validateActor(fixtures, actor) {
  demand(actorNames.some(name => fixtures[name]?.id === actor?.id && fixtures[name]?.login === actor?.login)
    && uuid.test(actor.id), 'FIXTURE_OWNERSHIP_REFUSED');
}

export async function retireFixtures(connection, fixtures) {
  const ids = actorNames.map(name => fixtures[name].id);
  return transaction(connection, async () => {
    const accounts = await connection.query("UPDATE identity.users SET status='disabled', authorization_revision=authorization_revision+1 WHERE user_id=ANY($1::uuid[])", [ids]);
    const sessions = await connection.query('UPDATE identity.spring_session SET creation_time=0,last_access_time=0,expiry_time=0 WHERE principal_name=ANY($1::text[])', [ids]);
    return { disabledAccounts: accounts.rowCount, expiredSessions: sessions.rowCount, fixturesRetained: true, databaseRetained: true };
  });
}

const FAULT_RESIDUE_QUERY = 'SELECT (SELECT count(*)::int FROM pg_namespace WHERE nspname=ANY($1::text[])) AS schemas, '
  + '(SELECT count(*)::int FROM pg_trigger t JOIN pg_class c ON c.oid=t.tgrelid '
  + "JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname='audit' "
  + 'AND t.tgname=ANY($2::text[])) AS triggers';

// Session-store outage surface: only the runtime role and the two session tables are
// touched, and only the four privileges the V4 migration granted it.
export const SESSION_ROLE = 'authority_pro_runtime';
export const SESSION_TABLES = Object.freeze(['identity.spring_session', 'identity.spring_session_attributes']);
export const SESSION_PRIVILEGES = Object.freeze(['SELECT', 'INSERT', 'UPDATE', 'DELETE']);

export async function sessionPrivileges(connection, role = SESSION_ROLE) {
  demand(role === SESSION_ROLE, 'STORE_FAULT_ROLE_INVALID');
  const state = [];
  for (const table of SESSION_TABLES) {
    for (const privilege of SESSION_PRIVILEGES) {
      const row = (await connection.query('SELECT has_table_privilege($1,$2,$3) AS granted',
        [role, table, privilege])).rows[0];
      state.push({ table, privilege, granted: row.granted === true });
    }
  }
  return state;
}

export function sessionControls(connection, fixtures, secrets, record, role = SESSION_ROLE) {
  const sessionId = jar => {
    const id = sessionIdentifier(jar.cookie('AUTHORITY_PRO_SESSION') ?? jar.lastSessionCookie());
    secrets.push(id);
    return id;
  };
  return {
    async clock(jar, actor, testCase) {
      validateActor(fixtures, actor);
      const values = clockValues(Date.now(), testCase);
      await transaction(connection, async () => {
        const result = await connection.query('UPDATE identity.spring_session SET creation_time=$1,last_access_time=$2,expiry_time=$3,max_inactive_interval=1800 '
          + 'WHERE session_id=$4 AND principal_name=$5', [values.creationTime, values.lastAccessTime, values.expiryTime, sessionId(jar), actor.id]);
        demand(result.rowCount === 1, 'SESSION_FIXTURE_MISSING');
      });
      record({ item: 3, name: `fixture-clock-${testCase.kind}-${testCase.offsetMs}`, status: 'PASS', observed: values });
      return values;
    },
    async throttle() {
      const result = await connection.query(
        'SELECT source, failures FROM identity.login_throttle ORDER BY source LIMIT 5');
      return result.rows.map(row => ({ source: String(row.source), failures: Number(row.failures) }));
    },
    // Real mid-run session-store outage: revoke exactly the four privileges V4 granted the
    // runtime role, then require every probe to have disappeared. The caller must restore
    // unconditionally; a refused revoke means the fixture surface is not the expected one.
    async storeOutage() {
      const before = await sessionPrivileges(connection, role);
      demand(before.every(entry => entry.granted), 'STORE_FAULT_RESIDUE');
      const quoted = `"${role.replace(/"/g, '""')}"`;
      await connection.query(`REVOKE ${SESSION_PRIVILEGES.join(', ')} ON ${SESSION_TABLES.join(', ')} FROM ${quoted}`);
      const after = await sessionPrivileges(connection, role);
      demand(after.every(entry => entry.granted === false), 'STORE_FAULT_NOT_APPLIED');
      record({ item: 3, name: 'fixture-store-outage-applied', status: 'PASS',
        observed: { role, tables: SESSION_TABLES, privileges: SESSION_PRIVILEGES } });
    },
    async storeRestore() {
      const quoted = `"${role.replace(/"/g, '""')}"`;
      await connection.query(`GRANT ${SESSION_PRIVILEGES.join(', ')} ON ${SESSION_TABLES.join(', ')} TO ${quoted}`);
      const after = await sessionPrivileges(connection, role);
      demand(after.every(entry => entry.granted), 'STORE_FAULT_RESTORE_FAILED');
      record({ item: 3, name: 'fixture-store-outage-restored', status: 'PASS',
        observed: { role, tables: SESSION_TABLES, privileges: SESSION_PRIVILEGES } });
    },
    // Deletes only the single source row this run created: launch preflight refuses any
    // preexisting row, and the matrix verifies the loopback source at the failure limit
    // before calling this. Any other shape refuses instead of deleting.
    async throttleReset() {
      return transaction(connection, async () => {
        const rows = (await connection.query(
          'SELECT source, failures FROM identity.login_throttle ORDER BY source')).rows
          .map(row => ({ source: String(row.source), failures: Number(row.failures) }));
        demand(rows.length === 1 && rows[0].source === THROTTLE_SOURCE && rows[0].failures >= THROTTLE_LIMIT,
          'THROTTLE_FIXTURE_MISSING');
        const deleted = await connection.query('DELETE FROM identity.login_throttle WHERE source=$1', [THROTTLE_SOURCE]);
        demand(deleted.rowCount === 1, 'THROTTLE_FIXTURE_MISSING');
        const remaining = (await connection.query('SELECT count(*)::int AS count FROM identity.login_throttle')).rows[0];
        demand(Number(remaining.count) === 0, 'THROTTLE_FIXTURE_MISSING');
        return { source: THROTTLE_SOURCE, failures: rows[0].failures, removed: deleted.rowCount };
      });
    },
    async persisted(jar, actor) {
      validateActor(fixtures, actor);
      const result = await connection.query('SELECT creation_time,last_access_time,expiry_time FROM identity.spring_session WHERE session_id=$1 AND principal_name=$2', [sessionId(jar), actor.id]);
      if (!result.rowCount) return { present: false, live: false };
      const row = result.rows[0];
      const now = Date.now();
      return { present: true, live: Number(row.expiry_time) > now && Number(row.creation_time) + 28800000 > now,
        creationTime: Number(row.creation_time), lastAccessTime: Number(row.last_access_time), expiryTime: Number(row.expiry_time) };
    },
    async mutate(actor, kind) {
      validateActor(fixtures, actor);
      demand(['revision', 'disabled', 'role', 'membership'].includes(kind), 'FIXTURE_MUTATION_INVALID');
      const snapshot = await transaction(connection, async () => {
        await context(connection, actor.id, fixtures.tenantA);
        const users = (await connection.query('SELECT status,authorization_revision FROM identity.users WHERE user_id=$1', [actor.id])).rows[0];
        const memberships = (await connection.query('SELECT active FROM tenancy.memberships WHERE user_id=$1 AND tenant_id=$2', [actor.id, fixtures.tenantA])).rows[0];
        const grants = (await connection.query('SELECT role_code FROM access.membership_roles WHERE user_id=$1 AND tenant_id=$2', [actor.id, fixtures.tenantA])).rows;
        if (kind === 'revision') await connection.query('UPDATE identity.users SET authorization_revision=authorization_revision+1 WHERE user_id=$1', [actor.id]);
        if (kind === 'disabled') await connection.query("UPDATE identity.users SET status='disabled' WHERE user_id=$1", [actor.id]);
        if (kind === 'membership') await connection.query('UPDATE tenancy.memberships SET active=false WHERE user_id=$1 AND tenant_id=$2', [actor.id, fixtures.tenantA]);
        if (kind === 'role') {
          demand(grants.length === 1 && grants[0].role_code === 'TENANT_OWNER', 'FIXTURE_ROLE_INVALID');
          await connection.query("UPDATE access.membership_roles SET role_code='TENANT_ADMIN' WHERE user_id=$1 AND tenant_id=$2", [actor.id, fixtures.tenantA]);
        }
        return { users, memberships, grants };
      });
      return () => transaction(connection, async () => {
        await context(connection, actor.id, fixtures.tenantA);
        await connection.query('UPDATE identity.users SET status=$1,authorization_revision=$2 WHERE user_id=$3', [snapshot.users.status, snapshot.users.authorization_revision, actor.id]);
        if (snapshot.memberships) await connection.query('UPDATE tenancy.memberships SET active=$1 WHERE user_id=$2 AND tenant_id=$3', [snapshot.memberships.active, actor.id, fixtures.tenantA]);
        if (kind === 'role') await connection.query('UPDATE access.membership_roles SET role_code=$1 WHERE user_id=$2 AND tenant_id=$3', [snapshot.grants[0].role_code, actor.id, fixtures.tenantA]);
      });
    },
    // Read-only view of the audit ledger: family C admissions by source, the newest admission,
    // and the family A/B record counts. No client value enters these rows by schema.
    async auditCounts() {
      return transaction(connection, async () => {
        const attempts = await connection.query('SELECT source_class, count(*)::int AS count FROM audit.security_attempts GROUP BY source_class ORDER BY source_class');
        const latest = await connection.query('SELECT reason_code, source_class, correlation_id, occurred_at FROM audit.security_attempts ORDER BY occurred_at DESC, attempt_id DESC LIMIT 1');
        const control = await connection.query('SELECT count(*)::int AS count FROM audit.control_plane_records');
        await context(connection, fixtures.owner.id, fixtures.tenantA);
        const tenant = await connection.query('SELECT count(*)::int AS count FROM audit.tenant_records WHERE tenant_id=$1', [fixtures.tenantA]);
        const row = latest.rows[0];
        return {
          attempts: Object.fromEntries(attempts.rows.map(item => [String(item.source_class), Number(item.count)])),
          latest: row ? { reason: row.reason_code, sourceClass: row.source_class,
            correlationId: row.correlation_id === null ? null : String(row.correlation_id),
            occurredAt: new Date(row.occurred_at).toISOString() } : null,
          controlPlaneRecords: Number(control.rows[0].count),
          tenantRecords: Number(tenant.rows[0].count),
        };
      });
    },
    // Temporary fault fixture (protocol section 6, R-019 precedent): one schema, one trigger
    // function and one trigger on audit.security_attempts, dropped in the same run. Residue from
    // an aborted earlier run refuses instead of being silently dropped.
    async auditFault(kind) {
      demand(['on', 'off'].includes(kind), 'AUDIT_FAULT_INVALID');
      if (kind === 'on') {
        await transaction(connection, async () => {
          const existing = (await connection.query(FAULT_RESIDUE_QUERY, [FAULT_SCHEMAS, FAULT_TRIGGERS])).rows[0];
          validateFaultResidue(existing.schemas, existing.triggers);
          await connection.query(`CREATE SCHEMA ${FAULT_SCHEMA}`);
          await connection.query(`CREATE FUNCTION ${FAULT_SCHEMA}.deny_attempt_insert() RETURNS trigger LANGUAGE plpgsql `
            + "AS $$ BEGIN RAISE EXCEPTION 'L08_FAULT_AUDIT_INSERT'; END $$");
          await connection.query(`CREATE TRIGGER ${FAULT_TRIGGER} BEFORE INSERT ON audit.security_attempts `
            + `FOR EACH ROW EXECUTE FUNCTION ${FAULT_SCHEMA}.deny_attempt_insert()`);
        });
        record({ item: 8, name: 'fixture-audit-fault-on', status: 'PASS',
          observed: { schema: FAULT_SCHEMA, trigger: FAULT_TRIGGER, table: 'audit.security_attempts', created: true } });
      } else {
        await transaction(connection, async () => {
          await connection.query(`DROP TRIGGER IF EXISTS ${FAULT_TRIGGER} ON audit.security_attempts`);
          await connection.query(`DROP FUNCTION IF EXISTS ${FAULT_SCHEMA}.deny_attempt_insert()`);
          await connection.query(`DROP SCHEMA IF EXISTS ${FAULT_SCHEMA}`);
        });
        const remaining = (await connection.query(FAULT_RESIDUE_QUERY, [FAULT_SCHEMAS, FAULT_TRIGGERS])).rows[0];
        demand(remaining.schemas === 0 && remaining.triggers === 0, 'AUDIT_FAULT_CLEANUP_FAILED');
        record({ item: 8, name: 'fixture-audit-fault-off', status: 'PASS',
          observed: { schema: FAULT_SCHEMA, trigger: FAULT_TRIGGER, dropped: true,
            remainingSchemas: remaining.schemas, remainingTriggers: remaining.triggers } });
      }
    },
  };
}

// Item 10 / H03: the retention purge and its durable proof share one transaction. The
// harness seeds three backdated run-owned rows (one per audit family), fails the COMMIT
// itself with a deferred constraint trigger, and reruns the canonical retention SQL from
// audit-retention.mjs to prove the deletions and the proof record commit together.
export function retentionControls(connection, fixtures, secrets, record) {
  void secrets;
  const cutoff = `now() - interval '${RETENTION_DAYS} days'`;
  return {
    async eligible() {
      return transaction(connection, async () => {
        const global = (await connection.query(
          `SELECT (SELECT count(*)::int FROM audit.control_plane_records WHERE occurred_at < ${cutoff}) AS control_plane_records, `
          + `(SELECT count(*)::int FROM audit.security_attempts WHERE occurred_at < ${cutoff}) AS security_attempts`)).rows[0];
        await context(connection, fixtures.owner.id, fixtures.tenantA);
        const tenant = (await connection.query(
          `SELECT count(*)::int AS tenant_records FROM audit.tenant_records WHERE tenant_id=$1 AND occurred_at < ${cutoff}`,
          [fixtures.tenantA])).rows[0];
        return { tenant_records: Number(tenant.tenant_records),
          control_plane_records: Number(global.control_plane_records),
          security_attempts: Number(global.security_attempts) };
      });
    },
    async seed() {
      const ids = { tenant: randomUUID(), control: randomUUID(), attempt: randomUUID() };
      await transaction(connection, async () => {
        await context(connection, fixtures.owner.id, fixtures.tenantA);
        const tenant = await connection.query(
          "INSERT INTO audit.tenant_records(record_id,occurred_at,action_code,action_version,actor_id,actor_kind,"
          + "target_type,target_id,schema_version,metadata,tenant_id) VALUES($1, now() - interval '100 days', "
          + "'l08.transaction.fixture', 1, $2, 'service', 'fixture', $3, 2, '{}'::jsonb, $4)",
          [ids.tenant, fixtures.owner.id, ids.tenant, fixtures.tenantA]);
        const control = await connection.query(
          "INSERT INTO audit.control_plane_records(record_id,occurred_at,action_code,action_version,actor_id,actor_kind,"
          + "target_type,target_id,schema_version,metadata) VALUES($1, now() - interval '100 days', "
          + "'l08.transaction.fixture', 1, $2, 'service', 'fixture', $3, 2, '{}'::jsonb)",
          [ids.control, fixtures.owner.id, ids.control]);
        const attempt = await connection.query(
          "INSERT INTO audit.security_attempts(attempt_id,occurred_at,reason_code,correlation_id,source_class) "
          + "VALUES($1, now() - interval '100 days', 'authorization_denied', NULL, 'l08-retention-fixture')",
          [ids.attempt]);
        demand(tenant.rowCount === 1 && control.rowCount === 1 && attempt.rowCount === 1, 'RETENTION_FIXTURE_SEED_FAILED');
      });
      record({ item: 10, name: 'fixture-retention-backdated', status: 'PASS',
        observed: { ids, offsetDays: 100, sourceClass: 'l08-retention-fixture' } });
      return ids;
    },
    async state(ids, runId) {
      return transaction(connection, async () => {
        const control = (await connection.query(
          'SELECT count(*)::int AS count FROM audit.control_plane_records WHERE record_id=$1', [ids.control])).rows[0];
        const attempt = (await connection.query(
          'SELECT count(*)::int AS count FROM audit.security_attempts WHERE attempt_id=$1', [ids.attempt])).rows[0];
        const proof = (await connection.query(
          "SELECT metadata FROM audit.control_plane_records WHERE record_id=$1 AND action_code='audit.retention.executed'",
          [runId])).rows[0];
        await context(connection, fixtures.owner.id, fixtures.tenantA);
        const tenant = (await connection.query(
          'SELECT count(*)::int AS count FROM audit.tenant_records WHERE record_id=$1', [ids.tenant])).rows[0];
        return { controlPresent: Number(control.count), attemptPresent: Number(attempt.count),
          tenantPresent: Number(tenant.count), proofPresent: Boolean(proof), proofMetadata: proof?.metadata ?? null };
      });
    },
    async clear(ids) {
      return transaction(connection, async () => {
        const control = await connection.query('DELETE FROM audit.control_plane_records WHERE record_id=$1', [ids.control]);
        const attempt = await connection.query('DELETE FROM audit.security_attempts WHERE attempt_id=$1', [ids.attempt]);
        await context(connection, fixtures.owner.id, fixtures.tenantA);
        const tenant = await connection.query('DELETE FROM audit.tenant_records WHERE record_id=$1', [ids.tenant]);
        return { tenant_records: tenant.rowCount, control_plane_records: control.rowCount, security_attempts: attempt.rowCount };
      });
    },
    // Deferred constraint trigger: the fault fires in the commit phase, after every purge
    // statement ran, so a commit that still succeeds would prove a partial-state defect.
    async commitFault(kind) {
      demand(['on', 'off'].includes(kind), 'COMMIT_FAULT_INVALID');
      if (kind === 'on') {
        await transaction(connection, async () => {
          const existing = (await connection.query(FAULT_RESIDUE_QUERY, [FAULT_SCHEMAS, FAULT_TRIGGERS])).rows[0];
          validateFaultResidue(existing.schemas, existing.triggers);
          await connection.query(`CREATE SCHEMA ${COMMIT_FAULT_SCHEMA}`);
          await connection.query(`CREATE FUNCTION ${COMMIT_FAULT_SCHEMA}.deny_commit() RETURNS trigger LANGUAGE plpgsql `
            + "AS $$ BEGIN RAISE EXCEPTION 'L08_FAULT_COMMIT'; END $$");
          await connection.query(`CREATE CONSTRAINT TRIGGER ${COMMIT_FAULT_TRIGGER} AFTER INSERT ON audit.control_plane_records `
            + `DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION ${COMMIT_FAULT_SCHEMA}.deny_commit()`);
        });
        record({ item: 10, name: 'fixture-commit-fault-on', status: 'PASS',
          observed: { schema: COMMIT_FAULT_SCHEMA, trigger: COMMIT_FAULT_TRIGGER,
            table: 'audit.control_plane_records', deferred: true } });
      } else {
        await transaction(connection, async () => {
          await connection.query(`DROP TRIGGER IF EXISTS ${COMMIT_FAULT_TRIGGER} ON audit.control_plane_records`);
          await connection.query(`DROP FUNCTION IF EXISTS ${COMMIT_FAULT_SCHEMA}.deny_commit()`);
          await connection.query(`DROP SCHEMA IF EXISTS ${COMMIT_FAULT_SCHEMA}`);
        });
        const remaining = (await connection.query(FAULT_RESIDUE_QUERY, [FAULT_SCHEMAS, FAULT_TRIGGERS])).rows[0];
        demand(remaining.schemas === 0 && remaining.triggers === 0, 'COMMIT_FAULT_CLEANUP_FAILED');
        record({ item: 10, name: 'fixture-commit-fault-off', status: 'PASS',
          observed: { schema: COMMIT_FAULT_SCHEMA, trigger: COMMIT_FAULT_TRIGGER, dropped: true,
            remainingSchemas: remaining.schemas, remainingTriggers: remaining.triggers } });
      }
    },
    async execute(runId) {
      const windowEnd = new Date();
      const windowStart = new Date(windowEnd.getTime() - RETENTION_DAYS * 24 * 60 * 60 * 1000);
      const sql = retentionTransaction(runId, windowStart.toISOString(), windowEnd.toISOString(), [fixtures.tenantA]);
      const results = await connection.query(sql);
      const rows = (Array.isArray(results) ? results : [results])
        .flatMap(result => result?.rows ?? []).filter(row => row && Object.hasOwn(row, 'table_name'));
      return { deleted: retentionDeleted(rows) };
    },
  };
}

// Single place that composes the matrix inputs: session helpers stay top-level,
// retention helpers stay nested under one key, and the record sink is shared.
export function matrixOptions({ owner, fixtures, password, secrets, record, client, role = SESSION_ROLE }) {
  return { fixtures: { ...fixtures, password }, client,
    ...sessionControls(owner, fixtures, secrets, record, role),
    retention: retentionControls(owner, fixtures, secrets, record),
    record };
}

async function databaseSnapshot(connection) {
  return (await connection.query("SELECT datname,pg_get_userbyid(datdba) AS db_owner,shobj_description(oid,'pg_database') AS marker,datacl::text,datallowconn,datconnlimit FROM pg_database ORDER BY datname")).rows;
}

async function validateTarget(connection, marker, phaseHeader, database = DATABASE) {
  const copy = database === COPY_DATABASE;
  const identity = (await connection.query('SELECT current_database() AS name,system_identifier::text AS system_identifier FROM pg_control_system()')).rows[0];
  validateDatabaseName(identity.name, copy);
  demand(identity.name === database, 'DATABASE_SELECTION_INVALID');
  const rows = await databaseSnapshot(connection);
  classifyCluster(rows.map(row => row.datname), copy);
  const target = rows.filter(row => row.datname === database);
  demand(classifyTarget(target, true, copy) === 'reusable' && target[0].marker === marker, 'TARGET_MARKER_DRIFT');
  if (copy) demand(marker === copyAuthorization(COPY_DATABASE), 'TARGET_MARKER_DRIFT');
  const history = (await connection.query('SELECT version,script,checksum,success FROM public.flyway_schema_history ORDER BY installed_rank')).rows;
  const migrations = readdirSync(join(root, migrationPath)).filter(name => /^V\d+__.*\.sql$/.test(name)).sort((a, b) => Number(a.match(/^V(\d+)/)[1]) - Number(b.match(/^V(\d+)/)[1]));
  demand(history.length === 10 && migrations.length === 10, 'MIGRATION_COUNT_INVALID');
  for (const [index, file] of migrations.entries()) {
    const source = readFileSync(join(root, migrationPath, file));
    const row = history[index];
    demand(row.version === String(index + 1) && row.script === file && row.success === true
      && row.checksum === flywayChecksum(source.toString('utf8'))
      && hash(source) === phaseHeader.data?.migrations?.[file], 'MIGRATION_HISTORY_DRIFT');
  }
  const flags = (await connection.query('SELECT rolname,rolsuper,rolcreatedb,rolcreaterole,rolreplication,rolbypassrls,rolinherit FROM pg_roles WHERE rolname=ANY($1::text[]) ORDER BY rolname', [[roles.owner, roles.runtime]])).rows;
  demand(flags.length === 2 && flags.every(row => ['rolsuper', 'rolcreatedb', 'rolcreaterole', 'rolreplication', 'rolbypassrls', 'rolinherit'].every(key => row[key] === false)), 'ROLE_PRIVILEGES_INVALID');
  return { identity, catalog: rows, history, roles: flags };
}

function launch(password, directory, abort,
  { environment = {}, removeKeys = [], args = [], capture = false, jarFile = join(root, jarPath), database = DATABASE } = {}) {
  const childEnvironment = { ...sanitizedEnvironment(process.env), AUTHORITY_PRO_MODE: 'data-local', AUTHORITY_PRO_DATABASE: database, ...environment };
  for (const key of removeKeys) delete childEnvironment[key];
  const child = spawn(join(root, jdkPath, 'bin/java.exe'), ['-Xmx256m', '-XX:MaxMetaspaceSize=128m', '-Djava.awt.headless=true',
    '-XX:-CreateCoredumpOnCrash', '-XX:ErrorFile=NUL', '-jar', jarFile, ...args], {
    cwd: directory, windowsHide: true, env: childEnvironment,
    stdio: ['pipe', 'pipe', 'pipe'],
  });
  child.output = { stdout: '', stderr: '' };
  const keep = (slot, chunk) => {
    if (child.output[slot].length < 8192) child.output[slot] += chunk;
  };
  if (capture) {
    child.stdout.setEncoding('utf8');
    child.stderr.setEncoding('utf8');
    child.stdout.on('data', chunk => keep('stdout', chunk));
    child.stderr.on('data', chunk => keep('stderr', chunk));
  } else {
    child.stdout.resume();
    child.stderr.resume();
  }
  child.on('error', () => abort.abort());
  child.stdin.on('error', () => abort.abort());
  const input = Buffer.from(`${password}\n`);
  child.stdin.end(input, () => input.fill(0));
  return child;
}

export function validateListener(pid, listeners) {
  demand(Number.isSafeInteger(pid) && pid > 0 && listeners.length === 1 && listeners[0] === pid, 'BACKEND_LISTENER_NOT_OWNED');
}

function verifyListener(child) {
  demand(child.exitCode === null && child.signalCode === null, 'BACKEND_STOPPED');
  const result = runText('powershell.exe', ['-NoLogo', '-NoProfile', '-NonInteractive', '-Command',
    "$ErrorActionPreference='Stop'; $p=@(Get-NetTCPConnection -State Listen -LocalPort 8080 -ErrorAction Stop | Select-Object -ExpandProperty OwningProcess -Unique); [Console]::Out.Write(($p -join ','))"]);
  validateListener(child.pid, result.split(',').map(Number));
}

// Waits for a child to terminate on its own within the deadline. The outage probe must
// never issue HTTP: a boot refusal is proven by the process leaving, not by a probe.
export async function waitExit(child, deadlineMs, signal) {
  const deadline = Date.now() + deadlineMs;
  while (Date.now() < deadline) {
    if (child.exitCode !== null || child.signalCode !== null) {
      return { exited: true, exitCode: child.exitCode ?? null, signalCode: child.signalCode ?? null };
    }
    demand(!signal?.aborted, 'RUN_INTERRUPTED');
    await delay(250, undefined, { signal });
  }
  return { exited: false, exitCode: child.exitCode ?? null, signalCode: child.signalCode ?? null };
}

// Refusal probes for the settings guard: each launch must leave by itself with code 2
// and the named token on stderr. The main-database variant proves the selection guard
// fires during settings parsing, before any database connection is attempted.
export const BOOT_REFUSALS = [
  { name: 'boot-env-override-refused', token: 'ENVIRONMENT_OVERRIDE_FORBIDDEN',
    environment: { SPRING_PROFILES_ACTIVE: 'l08-refusal-probe' } },
  { name: 'boot-command-line-refused', token: 'COMMAND_LINE_DISABLED', args: ['--server.port=8081'] },
  { name: 'boot-mode-invalid-refused', token: 'MODE_INVALID', environment: { AUTHORITY_PRO_MODE: 'l08-invalid' } },
  { name: 'boot-mode-without-database-refused', token: 'MAIN_DATABASE_NOT_QUALIFIED',
    removeKeys: ['AUTHORITY_PRO_DATABASE'] },
  { name: 'boot-main-database-selection-refused', token: 'DATABASE_SELECTION_INVALID',
    environment: { AUTHORITY_PRO_DATABASE: 'authority_pro' } },
];

// Descriptor faults are injected only into run-owned copies of the frozen jar. Each mutation
// targets the same packaged descriptor and must be rejected by the catalogue validator; the
// service still boots but the inventory may not serve a partial or fabricated module list.
export const CATALOGUE_FAULTS = Object.freeze([
  Object.freeze({ name: 'inventory-descriptor-fault-malformed', file: 'identity.json', code: 'MALFORMED_JSON',
    apply: () => '{\n' }),
  Object.freeze({ name: 'inventory-descriptor-fault-missing', file: 'identity.json', code: 'FIELD_MISSING',
    apply: text => text.replace(/\n\s*"trust": "first-party",/, '') }),
  Object.freeze({ name: 'inventory-descriptor-fault-incompatible', file: 'identity.json', code: 'CONSTANT_INVALID',
    apply: text => text.replace('"kind": "platform-module"', '"kind": "business-module"') }),
]);

export function catalogueFaultEntry(fault) {
  demand(typeof fault?.file === 'string' && /^[a-z]+\.json$/.test(fault.file), 'CATALOGUE_FAULT_INVALID');
  // The fat jar stores classpath resources under BOOT-INF/classes.
  return `BOOT-INF/classes/authority-pro/modules/${fault.file}`;
}

export function mutateCatalogueDescriptor(text, fault) {
  demand(typeof text === 'string' && typeof fault?.apply === 'function', 'CATALOGUE_FAULT_INVALID');
  const mutated = fault.apply(text);
  demand(typeof mutated === 'string' && mutated !== text, 'CATALOGUE_FAULT_MUTATION_INVALID');
  return Buffer.from(mutated, 'utf8');
}

export function catalogueFaultVerdict(observed) {
  return observed?.booted === true && observed.inventoryStatus === 503
    && observed.inventoryCode === 'INVENTORY_UNAVAILABLE'
    && observed.inventoryDetail === 'The module catalogue is unavailable.'
    && observed.modulesExposed === false && observed.validationCodeExposed === false
    && observed.anonymousStatus === 401 && observed.anonymousCode === 'AUTHENTICATION_REQUIRED';
}

export function payloadRecoveryVerdict(observed) {
  return observed?.httpStatus === 200 && /^[0-9a-f]{64}$/.test(observed?.payloadSha256 ?? '')
    && observed.payloadSha256 === observed.baselineSha256;
}

// A real JDBC statement timeout: the owner holds an ACCESS EXCLUSIVE lock on the grant
// catalogue read by the inventory authorization policy (setQueryTimeout(5)), so the probe
// fails closed through the documented boundary envelope instead of hanging.
export const TIMEOUT_LOCK_SQL = 'LOCK TABLE access.role_permissions IN ACCESS EXCLUSIVE MODE';

export function timeoutFaultVerdict(observed) {
  return observed?.httpStatus === 503 && observed.code === 'INVENTORY_UNAVAILABLE'
    && observed.type === 'urn:authority-pro:problem:inventory-unavailable'
    && observed.detail === 'The authorization service is unavailable.'
    && observed.elapsedMs >= 3000 && observed.leaked === false;
}

function runJar(args, code, cwd = root) {
  const result = spawnSync(join(root, jdkPath, 'bin/jar.exe'), args, { cwd,
    env: sanitizedEnvironment(process.env), encoding: 'utf8', windowsHide: true, timeout: 120000,
    maxBuffer: 4 * 1024 * 1024 });
  demand(!result.error && result.status === 0, code);
}

function buildCatalogueVariant({ frozenJar, variantJar, entry, fault, workRoot }) {
  const extractRoot = join(workRoot, 'extract');
  mkdirSync(extractRoot, { recursive: true });
  // jar extracts relative to its working directory and has no output-dir option.
  runJar(['--extract', '--file', frozenJar, entry], 'CATALOGUE_FAULT_TARGET_MISSING', extractRoot);
  const mutated = mutateCatalogueDescriptor(readFileSync(join(extractRoot, entry), 'utf8'), fault);
  const stagingRoot = join(workRoot, 'staging');
  mkdirSync(dirname(join(stagingRoot, entry)), { recursive: true });
  writeFileSync(join(stagingRoot, entry), mutated);
  copyFileSync(frozenJar, variantJar);
  runJar(['--update', '--file', variantJar, '-C', stagingRoot, '.'], 'CATALOGUE_VARIANT_BUILD_FAILED');
  const verifyRoot = join(workRoot, 'verify');
  mkdirSync(verifyRoot, { recursive: true });
  runJar(['--extract', '--file', variantJar, entry], 'CATALOGUE_VARIANT_VERIFY_FAILED', verifyRoot);
  demand(readFileSync(join(verifyRoot, entry)).equals(mutated), 'CATALOGUE_VARIANT_VERIFY_FAILED');
}

async function anonymousProbe(path, signal, budget) {
  demand(++budget.count <= budget.maximum, 'HTTP_BUDGET_EXCEEDED');
  let response;
  try {
    response = await fetch(`${baseUrl}${path}`, { redirect: 'error',
      signal: AbortSignal.any([signal, AbortSignal.timeout(5000)]) });
  } catch { refuse('HTTP_TRANSPORT_FAILED'); }
  const text = await response.text();
  let body = null;
  if (text) {
    try { body = JSON.parse(text); } catch { refuse('HTTP_BODY_NOT_JSON'); }
  }
  return { status: response.status, body };
}

async function ready(child, signal, budget) {
  const deadline = Date.now() + 90000;
  while (Date.now() < deadline) {
    demand(!signal.aborted && child.exitCode === null && child.signalCode === null, 'BACKEND_START_FAILED');
    demand(++budget.count <= budget.maximum, 'HTTP_BUDGET_EXCEEDED');
    try {
      const result = await fetch(`${baseUrl}/actuator/health/liveness`, { redirect: 'error', signal: AbortSignal.any([signal, AbortSignal.timeout(1500)]) });
      await result.body?.cancel();
      if (result.status === 200) return;
    } catch { /* Connection refusal is expected only during startup. */ }
    await delay(250, undefined, { signal });
  }
  refuse('BACKEND_START_TIMEOUT');
}

export async function main(args) {
  const options = parseArguments(args);
  if (options.command === 'plan') {
    console.log(JSON.stringify({ database: options.database, phaseA: options.phaseA, port: 8080, profile: 'data-local',
      maximumRequests: 600, deadlineMinutes: 10, minimumFreeMiB: 640, jvmHeapMiB: 256, jvmMetaspaceMiB: 128,
      effects: ['read catalog via disposable database only', 'seed seven run-owned accounts and two tenants in one transaction',
        'start one owned backend; HTTP checks and controlled session timestamps',
        'create and drop one temporary audit-insert fault trigger (schema, function, trigger on audit.security_attempts) inside this run',
        'seed three backdated run-owned audit rows and run the canonical retention purge/proof transaction with a temporary deferred COMMIT-phase trigger on audit.control_plane_records, created and dropped in this run; only run-seeded rows are eligible',
        'relaunch the same run-owned jar with a decoy runtime credential and expect a boot refusal, then relaunch with the normal credential and prove store recovery',
        'relaunch the same run-owned jar five times with a refused setting (forbidden environment override, command-line argument, invalid mode, missing database selection and the main database name) and expect exit code 2 without a listener',
        'revoke the runtime role session-table privileges mid-run to create a real store outage, probe the auth, inventory and anonymous surfaces, then restore the privileges and prove recovery',
        'build three run-owned copies of the frozen jar, each with one packaged descriptor mutated (malformed JSON, missing declaration, incompatible kind), boot each copy, probe the authorized inventory (503 without fabricated modules) and anonymous denial, then relaunch the untouched frozen jar and prove inventory recovery; the copies are deleted in this run',
        'hold an ACCESS EXCLUSIVE lock on access.role_permissions from the run-owned owner connection, probe the inventory boundary and expect the 5 s JDBC statement timeout to map to a bounded 503, then release the lock by ROLLBACK and prove payload recovery',
        'disable run-owned accounts and expire their sessions; retain fixtures and evidence'],
      excluded: ['main database connections', 'migrations', 'container lifecycle', 'browser',
        'global admission saturation (no budget-feasible saturation fault)',
        'main retention scope and any non-seeded purge', 'full L08 acceptance'],
    }, null, 2));
    return;
  }
  demand(process.platform === 'win32' && process.versions.node.split('.')[0] === '24', 'PLATFORM_UNSUPPORTED');
  validateEnvironment(process.env);
  guardMemory(freemem());
  demand(await portIsFree(8080), 'PORT_OCCUPIED');
  const phaseDirectory = join(root, 'tmp/l08-integrated', options.phaseA);
  const phaseHeader = JSON.parse(readFileSync(join(phaseDirectory, 'header.json'), 'utf8'));
  const phaseItems = JSON.parse(readFileSync(join(phaseDirectory, 'items.json'), 'utf8'));
  const database = options.database;
  const copy = database === COPY_DATABASE;
  const marker = validatePhaseA(phaseHeader, phaseItems);
  demand(phaseHeader.target.database === database, 'DATABASE_SELECTION_INVALID');
  const frozen = freezeInputs();
  demand(frozen.hashes[jarPath] === phaseHeader.artifacts.backendJar.sha256, 'PHASE_A_JAR_DRIFT');
  const packagedReceipt = join(root, 'backend/target/packaged-artifact.sha256');
  demand(existsSync(packagedReceipt), 'PACKAGED_RECEIPT_MISSING');
  validatePackagedReceipt(readFileSync(packagedReceipt, 'utf8'), frozen.hashes[jarPath]);
  const runId = randomUUID();
  const directory = join(root, 'tmp/l08-integrated', `http-${runId}`);
  mkdirSync(directory, { recursive: false });
  const secrets = [];
  const checks = [];
  const budget = { count: 0, maximum: 600 };
  const evidence = (name, value) => writeFileSync(join(directory, name), `${validateEvidence(value, secrets)}\n`, { flag: 'wx', mode: 0o600 });
  const record = check => {
    validateEvidence(check, secrets);
    recordCheck(check, checks, evidence);
  };
  const abort = new AbortController();
  const timeout = setTimeout(() => abort.abort(), 600000);
  const interrupt = () => abort.abort();
  process.once('SIGINT', interrupt);
  process.once('SIGTERM', interrupt);
  let admin;
  let owner;
  let backend;
  let stopping;
  const stopReports = [];
  const stopBackend = async () => {
    stopping ??= stopChild(backend);
    const child = backend;
    const result = await stopping;
    const portFree = await portIsFree(8080);
    stopReports.push({ status: result.status, exitCode: child?.exitCode ?? null,
      signalCode: child?.signalCode ?? null, portFree });
    return result;
  };
  const onAbort = () => { if (backend) void stopBackend(); };
  abort.signal.addEventListener('abort', onAbort, { once: true });
  let before;
  let target;
  let fixtures;
  let failure = null;
  let failureDetail = null;
  const databaseFailure = () => { failure ??= 'DATABASE_CONNECTION_LOST'; abort.abort(); };
  const cleanup = { databaseRetained: true, evidenceRetained: true, status: 'NOT RUN' };
  try {
    const { state, passwords } = accessLocalEnvironment();
    secrets.push(...Object.values(passwords));
    if (copy) verifyLiveCopyMarker(COPY_DATABASE, passwords[roles.admin], 'TARGET_MARKER_DRIFT');
    demand(state.containerId === phaseHeader.target.containerId, 'CONTAINER_ID_DRIFT');
    const dedicated = dockerState();
    demand(dedicated.running && dedicated.health === 'healthy', 'CONTAINER_NOT_HEALTHY');
    before = { dedicated, protected: protectedContainerSnapshot() };
    admin = new pg.Client(connectionOptions(database, roles.admin, passwords[roles.admin]));
    admin.on('error', databaseFailure);
    await admin.connect();
    target = await validateTarget(admin, marker, phaseHeader, database);
    owner = new pg.Client(connectionOptions(database, roles.owner, passwords[roles.owner]));
    owner.on('error', databaseFailure);
    await owner.connect();
    await owner.query('SET ROLE authority_pro_owner');
    demand((await owner.query("SELECT pg_try_advisory_lock(hashtextextended('authority-pro-l08-http',0)) AS acquired")).rows[0].acquired, 'CONCURRENT_RUN_REFUSED');
    const faultResidue = (await owner.query(FAULT_RESIDUE_QUERY, [FAULT_SCHEMAS, FAULT_TRIGGERS])).rows[0];
    evidence('fault-residue.json', { schemas: FAULT_SCHEMAS, triggers: FAULT_TRIGGERS, ...faultResidue });
    validateFaultResidue(faultResidue.schemas, faultResidue.triggers);
    const quiet = (await admin.query('SELECT (SELECT count(*)::int FROM identity.spring_session '
      + 'WHERE expiry_time > (extract(epoch from clock_timestamp())*1000)::bigint) AS sessions, '
      + '(SELECT count(*)::int FROM identity.login_throttle) AS throttle, '
      + '(SELECT count(*)::int FROM pg_stat_activity WHERE datname=$1 AND pid<>pg_backend_pid() AND pid<>$2) AS other_clients',
      [database, owner.processID])).rows[0];
    evidence('quiet-target.json', quiet);
    validateQuietTarget(quiet.sessions, quiet.other_clients, quiet.throttle);
    const storePrivileges = await sessionPrivileges(owner);
    evidence('store-fault-residue.json', storePrivileges);
    demand(storePrivileges.every(entry => entry.granted), 'STORE_FAULT_RESIDUE');
    evidence('header.json', { version: 1, kind: 'l08-http-phase-b', runId, phaseA: options.phaseA, phaseAHeader: hash(readFileSync(join(phaseDirectory, 'header.json'))),
      startedAt: new Date().toISOString(), frozen, target, environment: before, profile: 'data-local', acceptance: false });
    const password = decryptOperator();
    secrets.push(password);
    fixtures = fixturesFor(runId);
    evidence('fixtures.json', { revision: 1, ...fixtures });
    demand(!abort.signal.aborted, 'RUN_INTERRUPTED');
    await seedFixtures(owner, fixtures);
    evidence('seed.json', { committed: true, accounts: 7, tenants: 2, companies: 4, sites: 1 });
    demand(!abort.signal.aborted, 'RUN_INTERRUPTED');
    backend = launch(passwords[roles.runtime], directory, abort, { database });
    await ready(backend, abort.signal, budget);
    verifyListener(backend);
    const { runHttpMatrix } = await import('./l08-http-matrix.mjs');
    await runHttpMatrix(matrixOptions({ owner, fixtures, password, secrets, record, role: roles.runtime,
      client: options => createClient({ signal: abort.signal, secrets, budget, ...options }) }));
    demand(!abort.signal.aborted, 'RUN_DEADLINE_EXCEEDED');
    // Item 10 cross-reference: pooled JDBC reuse and rollback scope clearing stay the isolated
    // L05 qualification. No statement is re-executed here; only a completed L05 run that
    // recorded both checks and kept the main database unchanged is accepted.
    const l05Directory = join(root, 'tmp/l05-identity');
    const l05Runs = existsSync(l05Directory)
      ? readdirSync(l05Directory).filter(name => /^run-[0-9a-f-]+\.json$/.test(name)).map(name => {
        try {
          return { file: `tmp/l05-identity/${name}`, value: JSON.parse(readFileSync(join(l05Directory, name), 'utf8')) };
        } catch { return null; }
      }).filter(Boolean)
      : [];
    const l05Evidence = selectL05PoolEvidence(l05Runs, copy ? COPY_DATABASE : 'authority_pro_l05_identity_test');
    record({ item: 10, name: 'tx-pool-scope-clear-reuse',
      status: l05Evidence ? 'PASS' : 'FAIL',
      observed: l05Evidence
        ? { evidence: l05Evidence.file, runId: l05Evidence.value.runId, createdAt: l05Evidence.value.createdAt,
          checks: L05_POOL_CHECKS, mainDatabaseUnchanged: l05Evidence.value.mainDatabaseUnchanged }
        : { evidence: null, candidates: l05Runs.length },
      limits: [`not re-executed here: the L05 identity qualification exercises pooled JDBC reuse and rollback scope clearing on ${copy ? COPY_DATABASE : 'authority_pro_l05_identity_test'}`,
        'the reference is accepted only from a completed L05 run that recorded both checks and left the main database unchanged'] });
    // Item 8: operator-issued global revocation is CLI-only (no administrative HTTP route). The
    // guarded revoke-sessions-local mode runs on the disposable database against one live
    // run-owned session; the append must survive and the revoked session must fail closed.
    const revocationJar = createClient({ signal: abort.signal, secrets, budget });
    await revocationJar.request('GET', '/api/v1/auth/csrf');
    const revocationLogin = await revocationJar.request('POST', '/api/v1/auth/login',
      { body: { login: fixtures.auditor.login, password } });
    const revocationMe = await revocationJar.request('GET', '/api/v1/auth/me');
    const revocationTool = spawnSync(process.execPath,
      [join(root, 'tools/operator-sessions.mjs'), '--execute', '--database', database, '--account', fixtures.auditor.login],
      { cwd: root, encoding: 'utf8', windowsHide: true, timeout: 120000, maxBuffer: 64 * 1024,
        env: { ...process.env, AUTHORITY_PRO_SESSIONS_REVOKE: 'execute' } });
    const revocationCount = Number(/\bSESSIONS_REVOKE_OK\b.*\bsessions=(\d+)/.exec(revocationTool.stdout ?? '')?.[1] ?? NaN);
    const revokedMe = await revocationJar.request('GET', '/api/v1/auth/me');
    const revocationAudit = (await owner.query("SELECT target_id, actor_id, correlation_id, metadata->>'sessionsRevoked' AS sessions "
      + "FROM audit.control_plane_records WHERE action_code='identity.sessions.revoked_all' AND target_id=$1 "
      + 'ORDER BY occurred_at DESC, record_id DESC LIMIT 1', [fixtures.auditor.id])).rows[0];
    record({ item: 8, name: 'audit-operator-revocation-record',
      status: !revocationTool.error && revocationTool.status === 0
        && revocationLogin.status === 204 && revocationMe.status === 200
        && revokedMe.status === 401
        && ['AUTHENTICATION_REQUIRED', 'SESSION_EXPIRED'].includes(revokedMe.body?.code)
        && Number.isSafeInteger(revocationCount) && revocationCount >= 1
        && revocationAudit?.target_id === fixtures.auditor.id
        && Number(revocationAudit?.sessions) === revocationCount
        ? 'PASS' : 'FAIL',
      observed: { login: revocationLogin.status, meBefore: revocationMe.status,
        meAfter: revokedMe.status, code: revokedMe.body?.code ?? null,
        sessionsRevoked: Number.isSafeInteger(revocationCount) ? revocationCount : null,
        auditRows: revocationAudit ? 1 : 0, action: 'identity.sessions.revoked_all',
        auditTargetMatches: revocationAudit?.target_id === fixtures.auditor.id,
        operatorPresent: typeof revocationAudit?.actor_id === 'string',
        correlationId: revocationAudit?.correlation_id ?? null },
      limits: ['the guarded revoke-sessions-local packaged mode runs once on the disposable database; no administrative HTTP route exists',
        'the tool refuses without AUTHORITY_PRO_SESSIONS_REVOKE=execute, the packaged receipt and the 640 MiB floor'] });
    await revocationJar.request('POST', '/api/v1/auth/logout');
    demand(!abort.signal.aborted, 'RUN_DEADLINE_EXCEEDED');
    // Pre-fault inventory baseline: the catalogue-fault phase must restore exactly this payload.
    const baselineJar = createClient({ signal: abort.signal, secrets, budget });
    await baselineJar.request('GET', '/api/v1/auth/csrf');
    const baselineLogin = await baselineJar.request('POST', '/api/v1/auth/login',
      { body: { login: fixtures.owner.login, password } });
    const baselineInventory = await baselineJar.request('GET', '/api/v1/platform/inventory');
    await baselineJar.request('POST', '/api/v1/auth/logout');
    demand(baselineLogin.status === 204 && baselineInventory.status === 200 && baselineInventory.body,
      'CATALOGUE_BASELINE_FAILED');
    const baselineSha256 = hash(JSON.stringify(baselineInventory.body));
    evidence('catalogue-baseline.json', { sha256: baselineSha256,
      moduleCount: baselineInventory.body.modules?.length ?? null });
    // Item 9 timeout: the owner holds an ACCESS EXCLUSIVE lock on the grant catalogue read by
    // the inventory authorization policy (setQueryTimeout(5)). The probe must fail closed
    // through the documented boundary envelope instead of hanging; ROLLBACK releases the lock
    // and the same session must recover the exact pre-fault payload.
    const timeoutJar = createClient({ signal: abort.signal, secrets, budget });
    await timeoutJar.request('GET', '/api/v1/auth/csrf');
    const timeoutLogin = await timeoutJar.request('POST', '/api/v1/auth/login',
      { body: { login: fixtures.owner.login, password } });
    demand(timeoutLogin.status === 204, 'TIMEOUT_FAULT_LOGIN_FAILED');
    let timeoutOutage;
    await owner.query('BEGIN');
    try {
      await owner.query(TIMEOUT_LOCK_SQL);
      const startedAt = performance.now();
      const timedOut = await timeoutJar.request('GET', '/api/v1/platform/inventory');
      const elapsedMs = Math.round(performance.now() - startedAt);
      const serialized = JSON.stringify(timedOut.body ?? {});
      timeoutOutage = {
        httpStatus: timedOut.status,
        code: timedOut.body?.code ?? null,
        type: timedOut.body?.type ?? null,
        detail: timedOut.body?.detail ?? null,
        elapsedMs,
        leaked: serialized.includes(fixtures.tenantA) || serialized.includes(fixtures.companyA)
          || /SQL|stack|57014|Timeout/i.test(serialized),
      };
    } finally {
      await owner.query('ROLLBACK');
    }
    record({ item: 9, name: 'error-timeout-outage',
      status: timeoutFaultVerdict(timeoutOutage) ? 'PASS' : 'FAIL', observed: timeoutOutage,
      limits: [`the probe waits on ${TIMEOUT_LOCK_SQL} held in a run-owned transaction and released by ROLLBACK; elapsed time is measured in-process`] });
    const timeoutRecovery = await timeoutJar.request('GET', '/api/v1/platform/inventory');
    const timeoutRecoveryObserved = {
      httpStatus: timeoutRecovery.status,
      payloadSha256: timeoutRecovery.body ? hash(JSON.stringify(timeoutRecovery.body)) : null,
      baselineSha256,
    };
    record({ item: 9, name: 'error-timeout-recovery',
      status: payloadRecoveryVerdict(timeoutRecoveryObserved) ? 'PASS' : 'FAIL',
      observed: timeoutRecoveryObserved,
      limits: ['recovery reuses the same session and disposable database; the payload hash is compared to the pre-fault baseline'] });
    await timeoutJar.request('POST', '/api/v1/auth/logout');
    // Item 1/2 store-credential fault: relaunch the same run-owned jar with a decoy
    // runtime password. The boot-time runtime verification must refuse (process leaves,
    // no listener). The normal credential is relaunched afterwards to prove recovery.
    cleanup.backend = await stopBackend();
    cleanup.portFree = await portIsFree(8080);
    demand(cleanup.portFree, 'BACKEND_STOP_UNCONFIRMED');
    stopping = undefined;
    backend = launch(randomUUID(), directory, abort, { database });
    const refusal = await waitExit(backend, 60000, abort.signal);
    const refusalPortFree = await portIsFree(8080);
    if (!refusal.exited) await stopBackend();
    record({ item: 1, name: 'boot-store-credential-refused',
      status: refusal.exited && refusalPortFree ? 'PASS' : 'FAIL',
      observed: { exited: refusal.exited, exitCode: refusal.exitCode, signalCode: refusal.signalCode, portFree: refusalPortFree },
      ...(refusal.exited ? {} : { limits: ['still alive at 60 s and then force-stopped; no HTTP probe was issued'] }) });
    for (const variant of BOOT_REFUSALS) {
      demand(!abort.signal.aborted, 'RUN_DEADLINE_EXCEEDED');
      stopping = undefined;
      backend = launch(randomUUID(), directory, abort, { ...variant, capture: true, database });
      const outcome = await waitExit(backend, 30000, abort.signal);
      const portFree = await portIsFree(8080);
      if (!outcome.exited) await stopBackend();
      const tokenObserved = `${backend.output.stdout}${backend.output.stderr}`.includes(variant.token);
      record({ item: 1, name: variant.name,
        status: outcome.exited && outcome.exitCode === 2 && portFree && tokenObserved ? 'PASS' : 'FAIL',
        observed: { exited: outcome.exited, exitCode: outcome.exitCode, signalCode: outcome.signalCode,
          portFree, refusalToken: variant.token, tokenObserved },
        ...(outcome.exited ? {} : { limits: ['still alive at 30 s and then force-stopped; no HTTP probe was issued'] }) });
    }
    stopping = undefined;
    backend = launch(passwords[roles.runtime], directory, abort, { database });
    await ready(backend, abort.signal, budget);
    verifyListener(backend);
    const recoveryJar = createClient({ signal: abort.signal, secrets, budget });
    await recoveryJar.request('GET', '/api/v1/auth/csrf');
    const recoveryLogin = await recoveryJar.request('POST', '/api/v1/auth/login',
      { body: { login: fixtures.owner.login, password } });
    const recoveryLogout = await recoveryJar.request('POST', '/api/v1/auth/logout');
    record({ item: 2, name: 'auth-store-outage-recovery',
      status: recoveryLogin.status === 204 && recoveryLogout.status === 204 ? 'PASS' : 'FAIL',
      observed: { login: recoveryLogin.status, logout: recoveryLogout.status },
      limits: ['recovery uses the same run-owned jar and disposable database after the refusal'] });
    // Items 6/7: one mutated descriptor in a run-owned jar copy. The service must boot, keep
    // authorization intact, refuse the catalogue as a whole (no partial module list, no
    // validator detail) and deny anonymous reads; the untouched jar must then restore the
    // exact pre-fault payload.
    cleanup.backend = await stopBackend();
    cleanup.portFree = await portIsFree(8080);
    demand(cleanup.portFree, 'BACKEND_STOP_UNCONFIRMED');
    stopping = undefined;
    const frozenJarFile = join(root, jarPath);
    const frozenSha256 = hash(readFileSync(frozenJarFile));
    demand(frozenSha256 === phaseHeader.artifacts.backendJar.sha256, 'PHASE_A_JAR_DRIFT');
    const variantRoot = join(directory, 'catalogue-faults');
    const catalogueObservations = [];
    try {
      for (const fault of CATALOGUE_FAULTS) {
        demand(!abort.signal.aborted, 'RUN_DEADLINE_EXCEEDED');
        const variantJar = join(variantRoot, `${fault.name}.jar`);
        buildCatalogueVariant({ frozenJar: frozenJarFile, variantJar, entry: catalogueFaultEntry(fault),
          fault, workRoot: join(variantRoot, fault.name) });
        demand(hash(readFileSync(frozenJarFile)) === frozenSha256, 'FROZEN_JAR_MUTATED');
        stopping = undefined;
        backend = launch(passwords[roles.runtime], directory, abort, { jarFile: variantJar, database });
        await ready(backend, abort.signal, budget);
        verifyListener(backend);
        const faultJar = createClient({ signal: abort.signal, secrets, budget });
        await faultJar.request('GET', '/api/v1/auth/csrf');
        const faultLogin = await faultJar.request('POST', '/api/v1/auth/login',
          { body: { login: fixtures.owner.login, password } });
        demand(faultLogin.status === 204, 'CATALOGUE_FAULT_LOGIN_FAILED');
        const faultInventory = await faultJar.request('GET', '/api/v1/platform/inventory');
        const anonymous = await anonymousProbe('/api/v1/platform/inventory', abort.signal, budget);
        const serialized = JSON.stringify(faultInventory.body ?? {});
        const observed = {
          variant: fault.name,
          validationCode: fault.code,
          variantSha256: hash(readFileSync(variantJar)),
          booted: true,
          inventoryStatus: faultInventory.status,
          inventoryCode: faultInventory.body?.code ?? null,
          inventoryDetail: faultInventory.body?.detail ?? null,
          modulesExposed: serialized.includes('"modules"')
            || ['access', 'audit', 'identity', 'runtime', 'tenancy'].some(id => serialized.includes(`"${id}"`)),
          validationCodeExposed: serialized.includes(fault.code),
          anonymousStatus: anonymous.status,
          anonymousCode: anonymous.body?.code ?? null,
        };
        catalogueObservations.push(observed);
        record({ item: 6, name: fault.name,
          status: catalogueFaultVerdict(observed) ? 'PASS' : 'FAIL', observed,
          limits: ['the variant is a run-owned copy of the frozen jar with exactly one descriptor mutated; the source jar is verified unchanged'] });
        cleanup.backend = await stopBackend();
        cleanup.portFree = await portIsFree(8080);
        demand(cleanup.portFree, 'BACKEND_STOP_UNCONFIRMED');
        stopping = undefined;
      }
      record({ item: 7, name: 'inventory-error-does-not-fabricate',
        status: catalogueObservations.length === CATALOGUE_FAULTS.length
          && catalogueObservations.every(catalogueFaultVerdict) ? 'PASS' : 'FAIL',
        observed: { variants: catalogueObservations.map(entry => ({ variant: entry.variant,
          status: entry.inventoryStatus, code: entry.inventoryCode, modulesExposed: entry.modulesExposed })) },
        limits: ['each variant is booted and probed independently; no variant is reused'] });
      stopping = undefined;
      backend = launch(passwords[roles.runtime], directory, abort, { database });
      await ready(backend, abort.signal, budget);
      verifyListener(backend);
      const catalogueRecoveryJar = createClient({ signal: abort.signal, secrets, budget });
      await catalogueRecoveryJar.request('GET', '/api/v1/auth/csrf');
      const catalogueRecoveryLogin = await catalogueRecoveryJar.request('POST', '/api/v1/auth/login',
        { body: { login: fixtures.owner.login, password } });
      const catalogueRecoveryInventory = await catalogueRecoveryJar.request('GET', '/api/v1/platform/inventory');
      await catalogueRecoveryJar.request('POST', '/api/v1/auth/logout');
      const frozenAfter = hash(readFileSync(frozenJarFile));
      const recovery = {
        httpStatus: catalogueRecoveryInventory.status,
        payloadSha256: catalogueRecoveryInventory.body ? hash(JSON.stringify(catalogueRecoveryInventory.body)) : null,
        baselineSha256,
        frozenSha256,
        frozenUnchanged: frozenAfter === frozenSha256,
        login: catalogueRecoveryLogin.status,
      };
      record({ item: 7, name: 'inventory-catalogue-recovery',
        status: payloadRecoveryVerdict(recovery) && recovery.frozenUnchanged && recovery.login === 204 ? 'PASS' : 'FAIL',        observed: recovery,
        limits: ['recovery uses the untouched frozen jar and the same disposable database; the payload hash is compared to the pre-fault baseline'] });
    } finally {
      if (backend) {
        cleanup.backend = await stopBackend();
        cleanup.portFree = await portIsFree(8080);
      }
      rmSync(variantRoot, { recursive: true, force: true });
    }
    evidence('http-summary.json', { completed: true, requests: budget.count, acceptance: false });
  } catch (error) {
    const message = String(error?.message ?? '');
    failure ??= /^([A-Z][A-Z0-9_]+)(?: |$)/.exec(message)?.[1] ?? 'RUN_FAILED';
    if (failure === 'RUN_FAILED') failureDetail = message.slice(0, 200)
      .replace(/\$2[aby]\$\S+/g, '[redacted]').replace(/Bearer \S+/gi, '[redacted]')
      .replace(/AUTHORITY_PRO_SESSION=\S+/g, '[redacted]').replace(/XSRF-TOKEN=\S+/gi, '[redacted]');
  } finally {
    clearTimeout(timeout);
    process.removeListener('SIGINT', interrupt);
    process.removeListener('SIGTERM', interrupt);
    abort.signal.removeEventListener('abort', onAbort);
    if (backend) {
      cleanup.backend = await stopBackend();
      cleanup.portFree = await portIsFree(8080);
      if (cleanup.backend.status === 'forced-unconfirmed' || !cleanup.portFree) failure ??= 'BACKEND_STOP_UNCONFIRMED';
    }
    if (stopReports.length && !failure) {
      try {
        const verdict = ownedStopVerdict(stopReports, cleanup.portFree);
        record({ item: 1, name: 'owned-backend-stop-report',
          status: verdict.pass ? 'PASS' : 'FAIL', observed: verdict.observed,
          limits: ['the runner records every stop of its run-owned JVM: graceful, escalated, or already exited',
            'a forced-unconfirmed child or a still-bound port fails the subcheck'] });
      } catch { failure ??= 'BACKEND_STOP_CONFIRMATION_FAILED'; }
    }
    try {
      if (owner && fixtures) cleanup.fixtures = await retireFixtures(owner, fixtures);
      cleanup.status = 'PASS';
    } catch { cleanup.status = 'FAIL'; failure ??= 'FIXTURE_RETIRE_FAILED'; }
    try {
      if (admin && target && before) {
        const after = { dedicated: dockerState(), protected: protectedContainerSnapshot() };
        const catalog = await databaseSnapshot(admin);
        const preserved = JSON.stringify(after) === JSON.stringify(before) && JSON.stringify(catalog) === JSON.stringify(target.catalog);
        evidence('preservation.json', { before, after, catalogUnchanged: JSON.stringify(catalog) === JSON.stringify(target.catalog),
          mainConnectionMade: false, mainContentInspection: 'NOT RUN: prohibited', preserved });
        if (!preserved) failure ??= 'PRESERVATION_DRIFT';
      }
      demand(JSON.stringify(freezeInputs()) === JSON.stringify(frozen), 'FROZEN_INPUT_DRIFT');
    } catch { failure ??= 'PRESERVATION_CHECK_FAILED'; }
    for (const connection of [owner, admin]) { try { await connection?.end(); } catch { failure ??= 'DATABASE_DISCONNECT_FAILED'; } }
    evidence('cleanup.json', cleanup);
    evidence('items.json', { version: 1, completedAt: new Date().toISOString(), failure,
      ...(failureDetail ? { failureDetail } : {}), acceptance: false, items: summarizeItems(checks),
      limitations: ['HTTP subchecks are not complete L08 item acceptance', 'no browser, global admission saturation or install/activation fault',
        'the timeout fault uses a run-owned ACCESS EXCLUSIVE lock on access.role_permissions and is released by ROLLBACK in the same run',
        'descriptor faults are injected only into run-owned copies of the frozen jar; copies are deleted and the source jar hash is re-verified',
        'one temporary audit-insert fault trigger is created and dropped inside this run; residue refuses the next run',
        'one temporary deferred COMMIT-phase trigger is created and dropped inside this run; the retention purge covers run-seeded backdated rows only',
        'family C admissions carry no HTTP trace id, and HTTP self-service revocation writes no family A/B record; operator revocation audit is CLI-only',
        'pooled JDBC scope clearing remains the L05 qualification; no main content fingerprint', 'before expiry uses a 5-second margin; exact equality remains a fixed-clock unit proof',
        'phase A item 14 evidence remains in its original bundle, not promoted here'] });
  }
  console.log(`L08_HTTP_EVIDENCE tmp/l08-integrated/http-${runId}`);
  if (failure) refuse(failure);
  console.log('L08_HTTP_CHECKS_COMPLETED acceptance=false');
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main(process.argv.slice(2)).catch(error => {
    const code = /^([A-Z][A-Z0-9_]{2,})(?: |$)/.exec(error?.message ?? '')?.[1] ?? 'RUN_FAILED';
    console.error(`L08_HTTP_REFUSED_OR_FAILED ${code}; inspect non-secret evidence; no automatic retry`);
    process.exitCode = 1;
  });
}
