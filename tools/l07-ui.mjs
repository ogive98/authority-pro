import assert from 'node:assert/strict';
import { spawn, spawnSync } from 'node:child_process';
import { createHash, randomBytes, randomUUID } from 'node:crypto';
import { existsSync, lstatSync, mkdirSync, readFileSync, readdirSync, statSync, unlinkSync, writeFileSync, createWriteStream } from 'node:fs';
import http from 'node:http';
import { connect, createServer } from 'node:net';
import { extname, join, normalize, resolve, sep, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { freemem } from 'node:os';
import { setTimeout as delay } from 'node:timers/promises';
import pg from 'pg';
import { accessLocalEnvironment, ensureProvisioner, protectedContainerSnapshot } from './local-environment.mjs';
import { sanitizedEnvironment, validateMemory } from './local-data.mjs';
import { documentCsp } from './csp-hashes.mjs';
import { COPY_DATABASE, COPY_EVIDENCE_DIRECTORY, COPY_MARKER_PATTERN, copyAuthorization, verifyLiveCopyMarker } from './copy-target.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const directory = join(root, 'tmp/l07-ui');
const backend = join(root, 'backend');
const frontend = join(root, 'frontend');
const dist = join(frontend, 'dist/frontend/browser');
const jdk = join(root, 'tmp/l02/tooling/jdk-21.0.13+9');
const jar = join(backend, 'target/authority-pro-backend-0.0.1-SNAPSHOT.jar');
const databaseName = 'authority_pro_l07_ui_test';
const EXPECTED_MIGRATIONS = 10;
const mainDatabase = 'authority_pro';
const admin = 'authority_pro_operator';
const owner = 'authority_pro_owner';
const migrator = 'authority_pro_migrator';
const runtime = 'authority_pro_runtime';
const provisioner = 'authority_pro_provisioner';
const operatorLogin = 'l07-ui-operator';
export const EXPECTED_JOURNEYS = 11;
const companyName = 'UI company';
const companyB = '00000000-0000-4000-8000-000000000104';
const companyBName = 'UI company B';
const negativeActors = [
  { login: 'l08-ui-disabled', status: 'disabled', membership: 'none' },
  { login: 'l08-ui-no-scope', status: 'active', membership: 'none' },
  { login: 'l08-ui-inactive', status: 'active', membership: 'inactive' },
];
const marker = /^l07-ui-[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const systemDatabases = ['postgres', 'template0', 'template1'];
const retainedDatabases = ['authority_pro_l03_app_test', 'authority_pro_l03_app_restore', 'authority_pro_l03_probe',
  'authority_pro_l03_restore', 'authority_pro_l04_audit_test', 'authority_pro_l05_identity_test',
  'authority_pro_l06_inventory_test'];
const tenant = '00000000-0000-4000-8000-000000000101';
const company = '00000000-0000-4000-8000-000000000102';
const site = '00000000-0000-4000-8000-000000000103';
const sha = value => createHash('sha256').update(value).digest('hex');

export function validateDatabaseName(name, copy = false, evidenceDirectory = COPY_EVIDENCE_DIRECTORY) {
  if (copy && name === COPY_DATABASE) {
    copyAuthorization(COPY_DATABASE, evidenceDirectory);
    return name;
  }
  if (name !== databaseName) throw new Error('DATABASE_SELECTION_INVALID only authority_pro_l07_ui_test may be selected');
  return name;
}

export function parseArguments(args, evidenceDirectory = COPY_EVIDENCE_DIRECTORY) {
  if (!Array.isArray(args) || args.length < 1 || args.length > 2 || !['prepare', 'run', 'verify'].includes(args[0])
    || (args.length === 2 && args[1] !== '--copy-rehearsal')) {
    throw new Error('COMMAND_INVALID choose prepare, run or verify');
  }
  const copy = args.length === 2;
  if (copy) copyAuthorization(COPY_DATABASE, evidenceDirectory);
  return { command: args[0], copy };
}

export function validateOperatorLogin(login) {
  if (!/^[a-z][a-z0-9-]{2,63}$/.test(login ?? '')) throw new Error('OPERATOR_LOGIN_INVALID');
  return login;
}

export function validateSecretLines(lines) {
  if (!Array.isArray(lines) || lines.length !== 3) throw new Error('SECRET_LINES_INVALID exactly three secret lines are required');
  for (const line of [lines[0], lines[2]]) {
    if (typeof line !== 'string' || !/^[A-Za-z0-9_-]{32,256}$/.test(line)) throw new Error('SECRET_STRENGTH_INVALID');
  }
  validateOperatorLogin(lines[1]);
  return lines;
}

export function guardMemory(bytes, minimum = 640 * 1024 * 1024) {
  if (!Number.isFinite(bytes) || bytes < minimum) {
    throw new Error(`MEMORY_GUARD_REFUSED free memory below ${Math.round(minimum / 1048576)} MiB`);
  }
  validateMemory(bytes);
  return bytes;
}

export function classifyTarget(rows, evidenceExists, copy = false) {
  assert.ok(Array.isArray(rows));
  if (rows.length === 0) return copy ? 'missing' : 'absent';
  if (rows.length !== 1) throw new Error('DATABASE_MARKER_INVALID duplicate catalog rows');
  const [row] = rows;
  const expected = copy ? COPY_MARKER_PATTERN : marker;
  if (row.db_owner !== owner || !expected.test(row.marker ?? '')) {
    throw new Error('DATABASE_MARKER_INVALID the existing database is not an owned l07-ui database');
  }
  if (!evidenceExists) throw new Error('DATABASE_REUSE_UNAUTHORIZED no evidence file matches the existing marker');
  return 'reusable';
}

export function classifyCluster(names, copy = false) {
  assert.ok(Array.isArray(names));
  if (!names.includes(mainDatabase)) throw new Error('MAIN_DATABASE_MISSING authority_pro is absent');
  const known = [mainDatabase, databaseName, ...systemDatabases, ...retainedDatabases]
    .concat(copy ? [COPY_DATABASE] : []);
  const unknown = names.filter(name => !known.includes(name));
  if (unknown.length) throw new Error(`DATABASE_COLLISION unknown databases present: ${unknown.sort().join(', ')}`);
  return 'clean';
}

export function forbiddenEnvironmentKeys(environment) {
  return Object.keys(environment).filter(key =>
    /^(AUTHORITY_PRO_|SPRING_|SERVER_|MANAGEMENT_|PG|FLYWAY_|JDBC_|HIKARI_|DATABASE_|DB_|COMPOSE_)/i.test(key)
    && !['AUTHORITY_PRO_MODE', 'AUTHORITY_PRO_DATABASE'].includes(key));
}

export function redactSecrets(text) {
  return String(text).replace(/[A-Za-z0-9_-]{32,256}/g, token =>
    token.startsWith('authority_pro_') || token.startsWith('l07-ui-') || /^[A-Z][A-Z0-9_]*$/.test(token)
      ? token : '<redacted>');
}

export function requireFreshArtifact(artifactMs, newestMs, label) {
  if (!Number.isFinite(artifactMs)) throw new Error(`ARTIFACT_MISSING ${label}`);
  if (artifactMs < newestMs) throw new Error(`ARTIFACT_STALE ${label} predates its sources; rebuild it first`);
  return artifactMs;
}

export function collectJourneys(report) {
  const journeys = [];
  const walk = suites => {
    for (const suite of suites ?? []) {
      for (const spec of suite.specs ?? []) {
        const test = spec.tests?.[0];
        const annotations = [...(test?.annotations ?? []), ...(test?.results?.[0]?.annotations ?? [])];
        journeys.push({
          title: spec.title,
          status: test?.status ?? null,
          domSha256: annotations.find(entry => entry?.type === 'dom-sha256')?.description ?? null,
        });
      }
      walk(suite.suites);
    }
  };
  walk(report?.suites);
  return journeys;
}

export function validateJourneyReport(report, minimum) {
  const stats = report?.stats ?? {};
  const expected = Number(stats.expected ?? 0);
  if (!Number.isFinite(expected) || expected < minimum) throw new Error('JOURNEYS_INCOMPLETE');
  if ((stats.unexpected ?? 0) !== 0 || (stats.flaky ?? 0) !== 0) throw new Error('JOURNEYS_UNEXPECTED');
  if ((stats.skipped ?? 0) !== 0) throw new Error('JOURNEYS_SKIPPED');
  const journeys = collectJourneys(report);
  if (journeys.length !== expected) throw new Error('JOURNEYS_EVIDENCE_INVALID');
  const titles = new Set();
  for (const journey of journeys) {
    if (journey.status !== 'expected') throw new Error('JOURNEYS_EVIDENCE_INVALID');
    if (typeof journey.title !== 'string' || journey.title.trim() === '' || titles.has(journey.title)) {
      throw new Error('JOURNEYS_EVIDENCE_INVALID');
    }
    if (!/^[0-9a-f]{64}$/.test(journey.domSha256 ?? '')) throw new Error('JOURNEYS_EVIDENCE_INVALID');
    titles.add(journey.title);
  }
  return { journeys, titles: [...titles] };
}

function protect(value, decrypt = false) {
  if (process.platform !== 'win32') throw new Error('This local credential store requires Windows DPAPI');
  const operation = decrypt ? 'Unprotect' : 'Protect';
  const script = `Add-Type -AssemblyName System.Security; try { $bytes = [Convert]::FromBase64String([Console]::In.ReadToEnd()); $result = [System.Security.Cryptography.ProtectedData]::${operation}($bytes, $null, [System.Security.Cryptography.DataProtectionScope]::CurrentUser); [Console]::Out.Write([Convert]::ToBase64String($result)) } catch { exit 1 }`;
  const result = spawnSync('powershell.exe', ['-NoLogo', '-NoProfile', '-NonInteractive', '-Command', script],
    { input: Buffer.from(value).toString('base64'), encoding: 'utf8', windowsHide: true, timeout: 30000 });
  if (result.error || result.status !== 0) throw new Error('DPAPI_OPERATION_FAILED no credential output is displayed');
  return Buffer.from(result.stdout.trim(), 'base64');
}

function client(passwords, database, role = admin, write = false) {
  return new pg.Client({
    host: '127.0.0.1', port: 5434, user: role, password: passwords[role], database, ssl: false,
    application_name: 'authority-pro-l07-guard', connectionTimeoutMillis: 5000, query_timeout: 15000,
    options: `-c statement_timeout=15000 -c lock_timeout=3000 -c search_path=pg_catalog -c row_security=on${write ? '' : ' -c default_transaction_read_only=on'}`,
  });
}

async function query(passwords, database, text, values = [], write = false, role = admin) {
  const connection = client(passwords, database, role, write);
  try {
    await connection.connect();
    return (await connection.query(text, values)).rows;
  } catch (error) {
    throw new Error(`DATABASE_QUERY_FAILED ${String(error && error.code ? error.code : 'unknown')}`);
  } finally {
    await connection.end();
  }
}

async function fingerprint(passwords) {
  return (await query(passwords, mainDatabase, `
    SELECT md5(string_agg(value, '|' ORDER BY value)) AS fingerprint FROM (
      SELECT n.nspname || '.' || c.relname || ':' || c.relkind::text || ':' || c.relrowsecurity::text
        || ':' || c.relforcerowsecurity::text AS value
      FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
      WHERE n.nspname !~ '^pg_' AND n.nspname <> 'information_schema'
      UNION ALL
      SELECT 'history:' || version || ':' || script || ':' || checksum FROM public.flyway_schema_history
      UNION ALL
      SELECT 'rows:' || (SELECT count(*) FROM tenancy.tenants) || ':' || (SELECT count(*) FROM tenancy.companies)
        || ':' || (SELECT count(*) FROM tenancy.sites) || ':' || (SELECT count(*) FROM tenancy.memberships)
    ) catalog`))[0].fingerprint;
}

async function cluster(passwords) {
  return (await query(passwords, 'postgres', 'SELECT datname FROM pg_database ORDER BY datname')).map(row => row.datname);
}

async function identities(passwords) {
  return query(passwords, 'postgres',
    "SELECT datname, pg_get_userbyid(datdba) AS db_owner, shobj_description(oid, 'pg_database') AS marker, "
    + 'datallowconn, datconnlimit, datacl::text FROM pg_database ORDER BY datname');
}

async function targetRows(passwords, target = databaseName) {
  return query(passwords, 'postgres',
    'SELECT datname, pg_get_userbyid(datdba) AS db_owner, shobj_description(oid, \'pg_database\') AS marker '
    + 'FROM pg_database WHERE datname = $1', [target]);
}

function evidenceForMarker(value) {
  if (!existsSync(directory)) return false;
  return readdirSync(directory).filter(name => name.endsWith('.json')).some(name => {
    try {
      const record = JSON.parse(readFileSync(join(directory, name), 'utf8'));
      return record && record.marker === value;
    } catch { return false; }
  });
}

async function destination(passwords, target = databaseName, copy = false) {
  const rows = await targetRows(passwords, target);
  assert.equal(rows.length, 1, 'Target database disappeared');
  assert.equal(rows[0].db_owner, owner);
  assert.match(rows[0].marker ?? '', copy ? COPY_MARKER_PATTERN : marker);
  const acl = await query(passwords, 'postgres',
    `SELECT r.rolname, has_database_privilege(r.oid, $1, 'CONNECT') AS connect,
        has_database_privilege(r.oid, $1, 'CREATE') AS create, has_database_privilege(r.oid, $1, 'TEMP') AS temp
     FROM pg_roles r WHERE r.rolname = ANY($2::text[]) ORDER BY r.rolname`,
    [target, [migrator, runtime, provisioner]]);
  assert.deepEqual(acl, [migrator, provisioner, runtime].map(rolname =>
    ({ rolname, connect: true, create: false, temp: false })));
  const schema = await query(passwords, target,
    `SELECT pg_get_userbyid(nspowner) AS schema_owner, has_schema_privilege($1, 'public', 'USAGE') AS usage,
        has_schema_privilege($1, 'public', 'CREATE') AS create
     FROM pg_namespace WHERE nspname = 'public'`, [runtime]);
  assert.deepEqual(schema, [{ schema_owner: owner, usage: true, create: false }]);
}

function packagedArguments() {
  return ['-Xmx256m', '-XX:MaxMetaspaceSize=128m', '-Djava.awt.headless=true',
    '-XX:-CreateCoredumpOnCrash', '-XX:ErrorFile=NUL', '-jar', jar];
}

function packagedEnvironment(mode, target = databaseName, copy = false) {
  validateDatabaseName(target, copy);
  const environment = { ...sanitizedEnvironment(process.env), AUTHORITY_PRO_MODE: mode, AUTHORITY_PRO_DATABASE: target };
  const forbidden = forbiddenEnvironmentKeys(environment);
  if (forbidden.length) throw new Error(`ENVIRONMENT_UNSANITIZED ${forbidden.join(', ')}`);
  return environment;
}

function packaged(lines, mode, pattern, target = databaseName, copy = false) {
  if (!Array.isArray(lines) || lines.length < 1 || lines.length > 3) throw new Error('SECRET_LINES_INVALID');
  for (const line of lines) {
    if (typeof line !== 'string' || !/^[A-Za-z0-9_-]{32,256}$/.test(line) && !/^[a-z][a-z0-9-]{2,63}$/.test(line)) {
      throw new Error('SECRET_STRENGTH_INVALID');
    }
  }
  const input = Buffer.from(`${lines.join('\n')}\n`);
  try {
    const result = spawnSync(join(jdk, 'bin/java.exe'), packagedArguments(), {
      cwd: directory, windowsHide: true, timeout: 120000, maxBuffer: 8 * 1024 * 1024,
      env: packagedEnvironment(mode, target, copy), input });
    const label = `PACKAGED_${mode.toUpperCase().replaceAll('-', '_')}`;
    const stdout = result.stdout.toString('utf8');
    const stderrLine = redactSecrets(String(result.stderr ?? '').trim().split(/\r?\n/)[0] ?? '').slice(0, 160);
    if (result.error || result.status !== 0) {
      throw new Error(`${label}_FAILED status=${result.status ?? 'none'}${stderrLine ? ` stderr=${stderrLine}` : ''}`);
    }
    const match = stdout.split(/\r?\n/).map(line => line.match(pattern)).find(Boolean);
    if (!match) throw new Error(`${label}_UNEXPECTED lines=${stdout.split(/\r?\n/).filter(Boolean).length}`);
    return match;
  } finally {
    input.fill(0);
  }
}

async function seedFixtures(passwords, target = databaseName) {
  const connection = client(passwords, target, migrator, true);
  await connection.connect();
  try {
    await connection.query('SET ROLE authority_pro_owner');
    const users = await connection.query('SELECT user_id::text AS id FROM identity.users WHERE login_normalized = $1',
      [operatorLogin]);
    if (users.rows.length !== 1) throw new Error('OPERATOR_NOT_FOUND provision-local must run before fixture seeding');
    const operatorId = users.rows[0].id;
    const actors = {};
    await connection.query('BEGIN');
    try {
      await connection.query("SELECT set_config('app.user_id', $1, true)", [operatorId]);
      await connection.query("SELECT set_config('app.tenant_id', $1, true)", [tenant]);
      await connection.query("INSERT INTO tenancy.tenants (tenant_id, name) VALUES ($1, 'UI tenant') ON CONFLICT DO NOTHING", [tenant]);
      await connection.query("INSERT INTO tenancy.companies (tenant_id, company_id, name) VALUES ($1, $2, 'UI company') ON CONFLICT DO NOTHING", [tenant, company]);
      await connection.query("INSERT INTO tenancy.sites (tenant_id, company_id, site_id, name) VALUES ($1, $2, $3, 'UI site') ON CONFLICT DO NOTHING", [tenant, company, site]);
      await connection.query('INSERT INTO tenancy.memberships (user_id, tenant_id) VALUES ($1, $2) ON CONFLICT DO NOTHING', [operatorId, tenant]);
      await connection.query("INSERT INTO access.membership_roles (user_id, tenant_id, role_code, company_id) VALUES ($1, $2, 'TENANT_OWNER', $3) ON CONFLICT DO NOTHING", [operatorId, tenant, company]);
      await connection.query('INSERT INTO tenancy.companies (tenant_id, company_id, name) VALUES ($1, $2, $3) ON CONFLICT DO NOTHING', [tenant, companyB, companyBName]);
      await connection.query("INSERT INTO access.membership_roles (user_id, tenant_id, role_code, company_id) VALUES ($1, $2, 'TENANT_ADMIN', $3) ON CONFLICT DO NOTHING", [operatorId, tenant, companyB]);
      const credential = await connection.query('SELECT 1 FROM identity.password_credentials WHERE user_id = $1', [operatorId]);
      if (credential.rows.length !== 1) throw new Error('OPERATOR_CREDENTIALS_MISSING');
      for (const actor of negativeActors) {
        const existing = await connection.query('SELECT user_id::text AS id FROM identity.users WHERE login_normalized = $1', [actor.login]);
        const actorId = existing.rows.length === 1 ? existing.rows[0].id : randomUUID();
        if (existing.rows.length === 0) {
          await connection.query('INSERT INTO identity.users (user_id, login_normalized, display_name, status) VALUES ($1, $2, $2, $3)', [actorId, actor.login, actor.status]);
        } else {
          await connection.query('UPDATE identity.users SET status = $2 WHERE user_id = $1', [actorId, actor.status]);
        }
        await connection.query("INSERT INTO identity.password_credentials (user_id, password_hash, scheme) SELECT $1, password_hash, scheme FROM identity.password_credentials WHERE user_id = $2 ON CONFLICT (user_id) DO NOTHING", [actorId, operatorId]);
        if (actor.membership === 'inactive') {
          await connection.query("SELECT set_config('app.user_id', $1, true)", [actorId]);
          await connection.query('INSERT INTO tenancy.memberships (user_id, tenant_id, active) VALUES ($1, $2, false) ON CONFLICT (user_id, tenant_id) DO UPDATE SET active = false', [actorId, tenant]);
          await connection.query("SELECT set_config('app.user_id', $1, true)", [operatorId]);
        }
        actors[actor.login] = actorId;
      }
      await connection.query('COMMIT');
    } catch (error) {
      await connection.query('ROLLBACK');
      throw error;
    }
    return { operatorId, tenant, company, companyB, site, actors };
  } catch (error) {
    const reason = redactSecrets(String(error && error.message ? error.message : error).split(/\r?\n/)[0]).slice(0, 160);
    throw new Error(`FIXTURE_SEED_FAILED ${String(error && error.code ? error.code : 'refused')}${reason ? ` ${reason}` : ''}`);
  } finally {
    await connection.end();
  }
}

async function operatorId(passwords, target = databaseName) {
  const connection = client(passwords, target, migrator, false);
  await connection.connect();
  try {
    await connection.query('SET ROLE authority_pro_owner');
    const rows = await connection.query('SELECT user_id::text AS id FROM identity.users WHERE login_normalized = $1',
      [operatorLogin]);
    return rows.rows.length === 1 ? rows.rows[0].id : null;
  } finally {
    await connection.end();
  }
}

async function guardCount(passwords, target = databaseName) {
  const connection = client(passwords, target, migrator, false);
  await connection.connect();
  try {
    await connection.query('SET ROLE authority_pro_owner');
    const table = await connection.query("SELECT to_regclass('identity.provisioning_guard') AS name");
    if (!table.rows[0].name) return 0;
    const rows = await connection.query('SELECT count(*)::int AS n FROM identity.provisioning_guard');
    return rows.rows[0].n;
  } finally {
    await connection.end();
  }
}

async function resetCopyGuard(passwords, target) {
  const connection = client(passwords, target, migrator, true);
  await connection.connect();
  try {
    await connection.query('SET ROLE authority_pro_owner');
    await connection.query('DELETE FROM identity.provisioning_guard');
  } finally {
    await connection.end();
  }
}

function tree(path) {
  const stat = lstatSync(path);
  assert.ok(stat.isDirectory() && !stat.isSymbolicLink());
  return readdirSync(path).flatMap(name => {
    const child = join(path, name);
    const childStat = lstatSync(child);
    assert.ok(!childStat.isSymbolicLink());
    return childStat.isDirectory() ? tree(child) : [child];
  });
}

function newestSource(paths) {
  return paths.filter(path => existsSync(path)).flatMap(path =>
    (statSync(path).isDirectory() ? tree(path) : [path]).map(file => statSync(file).mtimeMs))
    .reduce((latest, value) => Math.max(latest, value), 0);
}

function assertPortFree(port, host = '127.0.0.1') {
  return new Promise((resolvePromise, reject) => {
    const server = createServer();
    server.once('error', () => reject(new Error(`PORT_OCCUPIED ${host}:${port}; no service will be stopped`)));
    server.listen({ host, port, exclusive: true }, () => server.close(resolvePromise));
  });
}

async function stage(label, work) {
  try {
    return await work();
  } catch (error) {
    const detail = redactSecrets(String(error && error.message ? error.message : error).split(/\r?\n/)[0]).slice(0, 200);
    throw new Error(`${label}_FAILED ${detail}`);
  }
}

async function provisionOperator(passwords, target = databaseName, copy = false) {
  const operatorPassword = randomBytes(32).toString('base64url');
  packaged([passwords[provisioner], operatorLogin, operatorPassword], 'provision-local', /^OPERATOR_PROVISIONED$/,
    target, copy);
  writeFileSync(join(directory, 'operator.dpapi'), protect(Buffer.from(operatorPassword)), { flag: 'wx', mode: 0o600 });
}

async function prepare(passwords, copy = false) {
  const target = copy ? COPY_DATABASE : databaseName;
  guardMemory(freemem());
  const containers = protectedContainerSnapshot();
  const beforeMain = await fingerprint(passwords);
  const beforeIdentities = (await identities(passwords)).filter(row => row.datname !== target);
  classifyCluster(beforeIdentities.map(row => row.datname), copy);
  const rows = await targetRows(passwords, target);
  mkdirSync(directory, { recursive: true });
  const runId = randomUUID();
  const credentialPath = join(directory, 'operator.dpapi');
  let markerText;
  let migrations;
  let fixtures;
  let state;
  let guardReset = false;
  if (copy) {
    state = classifyTarget(rows, true, true);
    if (state !== 'reusable') throw new Error('COPY_TARGET_MISSING the fixed rehearsal copy is absent');
    const expectedMarker = copyAuthorization(COPY_DATABASE);
    assert.equal(rows[0].marker, expectedMarker,
      'DATABASE_MARKER_INVALID the copy marker differs from the passed rehearsal evidence');
    verifyLiveCopyMarker(COPY_DATABASE, passwords[admin], 'L07_UI_FAILED');
    markerText = rows[0].marker;
    await stage('COPY_GRANT', async () => {
      await query(passwords, 'postgres',
        `GRANT CONNECT ON DATABASE ${target} TO ${migrator}, ${runtime}, ${provisioner}`, [], true);
    });
    const appliedBefore = Number((await query(passwords, target,
      'SELECT count(*) AS n FROM public.flyway_schema_history WHERE success'))[0].n);
    if (appliedBefore !== EXPECTED_MIGRATIONS) {
      throw new Error(`COPY_TARGET_NOT_MIGRATED the rehearsal copy must carry ${EXPECTED_MIGRATIONS} applied migrations`);
    }
    migrations = await stage('MIGRATION', async () => {
      const count = Number(packaged([passwords[migrator]], 'migrate-local', /^MIGRATION_OK count=(\d+)$/, target, copy)[1]);
      if (count !== 0) throw new Error(`MIGRATION_COUNT_UNEXPECTED expected 0 on the rehearsal copy, observed ${count}`);
      return count;
    });
    if (await operatorId(passwords, target)) {
      if (!existsSync(credentialPath)) {
        throw new Error('OPERATOR_CREDENTIALS_MISSING the rehearsal copy operator has no local credential store');
      }
    } else {
      if ((await guardCount(passwords, target)) !== 0) {
        await stage('COPY_GUARD_RESET', () => resetCopyGuard(passwords, target));
        guardReset = true;
      }
      if (existsSync(credentialPath)) {
        const existing = protect(readFileSync(credentialPath), true).toString('utf8');
        await stage('OPERATOR_PROVISIONING', async () => {
          packaged([passwords[provisioner], operatorLogin, existing], 'provision-local',
            /^OPERATOR_PROVISIONED$/, target, copy);
        });
      } else {
        await stage('OPERATOR_PROVISIONING', () => provisionOperator(passwords, target, copy));
      }
    }
  } else {
    state = classifyTarget(rows, rows.length === 1 ? evidenceForMarker(rows[0].marker) : false);
    if (state === 'absent') {
      markerText = `l07-ui-${runId}`;
      writeFileSync(join(directory, `provision-${runId}.json`),
        `${JSON.stringify({ version: 1, runId, marker: markerText, createdAt: new Date().toISOString() }, null, 2)}\n`,
        { flag: 'wx', mode: 0o600 });
      await stage('DATABASE_PROVISION', async () => {
        await query(passwords, 'postgres',
          `CREATE DATABASE ${target} OWNER ${owner} TEMPLATE template0 ALLOW_CONNECTIONS false CONNECTION LIMIT 8`, [], true);
        await query(passwords, 'postgres', `REVOKE ALL ON DATABASE ${target} FROM PUBLIC`, [], true);
        await query(passwords, 'postgres', `GRANT CONNECT ON DATABASE ${target} TO ${migrator}, ${runtime}, ${provisioner}`, [], true);
        await query(passwords, 'postgres', `COMMENT ON DATABASE ${target} IS '${markerText}'`, [], true);
        await query(passwords, 'postgres', `ALTER DATABASE ${target} ALLOW_CONNECTIONS true`, [], true);
        await query(passwords, target,
          `ALTER SCHEMA public OWNER TO ${owner}; REVOKE ALL ON SCHEMA public FROM PUBLIC; GRANT USAGE ON SCHEMA public TO ${migrator}, ${runtime}`, [], true);
      });
      migrations = await stage('MIGRATION', async () => {
        const count = Number(packaged([passwords[migrator]], 'migrate-local', /^MIGRATION_OK count=(\d+)$/)[1]);
        if (count !== EXPECTED_MIGRATIONS) throw new Error(`MIGRATION_COUNT_UNEXPECTED expected ${EXPECTED_MIGRATIONS}, observed ${count}`);
        return count;
      });
      await stage('OPERATOR_PROVISIONING', () => provisionOperator(passwords));
    } else if (existsSync(credentialPath)) {
      markerText = rows[0].marker;
      migrations = await stage('MIGRATION', async () => {
        const count = Number(packaged([passwords[migrator]], 'migrate-local', /^MIGRATION_OK count=(\d+)$/)[1]);
        // A retained draft may legitimately receive migrations released after it was created.
        const applied = Number((await query(passwords, target,
          'SELECT count(*) AS n FROM public.flyway_schema_history WHERE success'))[0].n);
        assert.equal(applied, EXPECTED_MIGRATIONS, 'The retained draft must carry every released migration');
        return count;
      });
      if (!(await operatorId(passwords))) throw new Error('OPERATOR_NOT_FOUND the retained draft lost its operator');
    } else {
      // Incomplete draft: finish it in place; no drop, no recreation.
      markerText = rows[0].marker;
      if ((await guardCount(passwords)) !== 0) {
        throw new Error('OPERATOR_CREDENTIALS_MISSING the retained draft was provisioned but lost its store');
      }
      migrations = await stage('MIGRATION', async () =>
        Number(packaged([passwords[migrator]], 'migrate-local', /^MIGRATION_OK count=(\d+)$/)[1]));
      await stage('OPERATOR_PROVISIONING', () => provisionOperator(passwords));
    }
  }
  fixtures = await stage('FIXTURES', () => seedFixtures(passwords, target));
  await stage('DESTINATION', () => destination(passwords, target, copy));
  await stage('VERIFICATION', async () => {
    const afterMain = await fingerprint(passwords);
    const afterIdentities = (await identities(passwords)).filter(row => row.datname !== target);
    assert.equal(afterMain, beforeMain, 'Main database changed during preparation');
    assert.deepEqual(afterIdentities, beforeIdentities, 'Other database identities changed during preparation');
    classifyCluster(afterIdentities.map(row => row.datname), copy);
    assert.deepEqual(protectedContainerSnapshot(), containers, 'Concurrent container lifecycle changes observed');
  });
  writeFileSync(join(directory, `run-${runId}.json`), `${JSON.stringify({
    version: 1, runId, database: target, copyRehearsal: copy, marker: markerText, state, migrations, operatorLogin,
    fixtures, guardReset, createdAt: new Date().toISOString(), jar: sha(readFileSync(jar)),
    mainDatabaseUnchanged: true, otherDatabasesUnchanged: true, protectedContainersUnchanged: true,
    databaseRetained: true }, null, 2)}\n`, { flag: 'wx', mode: 0o600 });
  console.log(`L07_UI_PREPARE_OK state=${state} marker=${markerText} migrations=${migrations}`);
  console.log(`L07_EVIDENCE tmp/l07-ui/run-${runId}.json`);
}

function startBackend(password, target = databaseName, copy = false) {
  const environment = packagedEnvironment('data-local', target, copy);
  const log = join(directory, `l07-ui-backend-${randomUUID()}.log`);
  const sink = createWriteStream(log, { flags: 'w', mode: 0o600 });
  const child = spawn(join(jdk, 'bin/java.exe'), packagedArguments(), { cwd: directory, windowsHide: true, env: environment });
  child.stdout.pipe(sink);
  child.stderr.pipe(sink);
  const input = Buffer.from(`${password}\n`);
  child.stdin.end(input, () => input.fill(0));
  child.backendLog = log;
  return child;
}

async function waitFor(url, child, timeoutMs, label) {
  const deadline = Date.now() + timeoutMs;
  let last = 'none';
  let body = '';
  while (Date.now() < deadline) {
    if (child.exitCode !== null) throw new Error(`${label}_STOPPED before readiness`);
    try {
      const response = await fetch(url, { signal: AbortSignal.timeout(2000) });
      const challenge = response.headers.get('www-authenticate');
      last = `HTTP ${response.status}${challenge ? ` www=${challenge}` : ''}`;
      if (response.ok) return;
      if (!body) body = (await response.text()).slice(0, 200);
    } catch (error) {
      last = error && error.name === 'TimeoutError' ? 'request timeout' : 'connection refused';
    }
    await delay(200);
  }
  const port = new URL(url).port;
  const listening = await new Promise(resolvePromise => {
    const socket = connect({ host: '127.0.0.1', port: Number(port) }, () => { socket.destroy(); resolvePromise('listening'); });
    socket.once('error', () => resolvePromise('closed'));
    socket.setTimeout(2000, () => { socket.destroy(); resolvePromise('closed'); });
  });
  throw new Error(`${label}_TIMEOUT last=${last} body=${redactSecrets(body || 'none')} port=${listening}`
    + `${child.backendLog ? ` log=${child.backendLog.replace(root, '.')}` : ''}`);
}

function startFrontend(port) {
  const base = resolve(dist);
  // The document policy comes from the deployed build, exactly as the proxy template expects.
  const policy = documentCsp(readFileSync(join(base, 'index.html'), 'utf8'));
  const types = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
    '.css': 'text/css; charset=utf-8', '.ico': 'image/x-icon', '.json': 'application/json',
    '.svg': 'image/svg+xml', '.woff2': 'font/woff2', '.txt': 'text/plain; charset=utf-8' };
  const server = http.createServer((request, response) => {
    if (request.url.startsWith('/api/')) {
      const upstream = http.request({ host: '127.0.0.1', port: 8080, path: request.url, method: request.method,
        headers: { ...request.headers, host: '127.0.0.1:8080' } }, reply => {
        response.writeHead(reply.statusCode ?? 502, reply.headers);
        reply.pipe(response);
      });
      upstream.on('error', () => { if (!response.headersSent) response.writeHead(502); response.end(); });
      request.pipe(upstream);
      return;
    }
    const relative = decodeURIComponent(request.url.split('?')[0]).replace(/^[\\/]+/, '');
    const candidate = normalize(join(base, relative === '' ? 'index.html' : relative));
    const inside = candidate.toLowerCase().startsWith(`${base.toLowerCase()}${sep}`);
    const direct = inside && existsSync(candidate) && statSync(candidate).isFile();
    const file = direct ? candidate : join(base, 'index.html');
    const body = readFileSync(file);
    const type = types[extname(file)] ?? 'application/octet-stream';
    const headers = { 'Content-Type': type, 'Cache-Control': 'no-store' };
    if (type.startsWith('text/html')) headers['Content-Security-Policy'] = policy;
    response.writeHead(200, headers);
    response.end(body);
  });
  return new Promise((resolvePromise, reject) => {
    server.once('error', () => reject(new Error('FRONTEND_SERVER_FAILED')));
    server.listen({ host: '127.0.0.1', port }, () => resolvePromise(server));
  });
}

async function stop(child, label) {
  if (child.exitCode !== null) return;
  const closed = new Promise(resolvePromise => child.once('close', resolvePromise));
  child.kill();
  const stopped = await Promise.race([closed.then(() => true), delay(10000).then(() => false)]);
  if (!stopped) {
    child.kill('SIGKILL');
    if (!(await Promise.race([closed.then(() => true), delay(5000).then(() => false)]))) {
      throw new Error(`${label}_STOP_FAILED owned process remains`);
    }
  }
}

async function run(passwords, copy = false) {
  const target = copy ? COPY_DATABASE : databaseName;
  guardMemory(freemem());
  const playwrightPackage = join(root, 'node_modules/@playwright/test/package.json');
  if (!existsSync(playwrightPackage)) throw new Error('PLAYWRIGHT_NOT_INSTALLED install the pinned @playwright/test runner first');
  const rows = await targetRows(passwords, target);
  if (copy) {
    const expectedMarker = copyAuthorization(COPY_DATABASE);
    if (classifyTarget(rows, true, true) !== 'reusable') throw new Error('COPY_TARGET_MISSING the fixed rehearsal copy is absent');
    assert.equal(rows[0].marker, expectedMarker,
      'DATABASE_MARKER_INVALID the copy marker differs from the passed rehearsal evidence');
    verifyLiveCopyMarker(COPY_DATABASE, passwords[admin], 'L07_UI_FAILED');
  } else {
    classifyTarget(rows, rows.length === 1 ? evidenceForMarker(rows[0].marker) : false);
  }
  classifyCluster((await identities(passwords)).map(row => row.datname), copy);
  await destination(passwords, target, copy);
  // The boot jar is reproducible (pinned outputTimestamp); the compiled class carries the real build time.
  requireFreshArtifact(statSync(join(backend, 'target/classes/com/authoritypro/platform/AuthorityProApplication.class')).mtimeMs,
    newestSource([join(backend, 'src/main'), join(backend, 'src/test'), join(backend, 'pom.xml')]), 'backend build');
  requireFreshArtifact(statSync(join(dist, 'index.html')).mtimeMs,
    newestSource([join(frontend, 'src'), join(frontend, 'angular.json'), join(frontend, 'package.json')]), 'frontend dist');
  await assertPortFree(8080);
  await assertPortFree(4200);
  const containers = protectedContainerSnapshot();
  const beforeMain = await fingerprint(passwords);
  const beforeIdentities = await identities(passwords);
  const runId = randomUUID();
  const markerText = rows[0].marker;
  const credentialPath = join(directory, 'operator.dpapi');
  if (!existsSync(credentialPath)) throw new Error('OPERATOR_CREDENTIALS_MISSING');
  const operatorPassword = protect(readFileSync(credentialPath), true).toString('utf8');
  const secretFile = join(directory, `secret-${runId}.tmp`);
  const reportFile = join(directory, `playwright-${runId}.json`);
  writeFileSync(secretFile, operatorPassword, { flag: 'wx', mode: 0o600 });
  let backendChild;
  let frontendServer;
  try {
    backendChild = startBackend(passwords[runtime], target, copy);
    await waitFor('http://127.0.0.1:8080/actuator/health/liveness', backendChild, 90000, 'BACKEND');
    frontendServer = await startFrontend(4200);
    await waitFor('http://127.0.0.1:4200/', { exitCode: null }, 30000, 'FRONTEND');
    const cli = join(root, 'node_modules/@playwright/test/cli.js');
    assert.ok(existsSync(cli), 'PLAYWRIGHT_CLI_MISSING');
    const child = spawn(process.execPath, [cli, 'test', '--config', join(root, 'tools/e2e/playwright.config.mjs')], {
      cwd: root, windowsHide: true, timeout: 240000,
      env: { ...sanitizedEnvironment(process.env), L07_BASE_URL: 'http://127.0.0.1:4200',
        L07_OPERATOR_LOGIN: operatorLogin, L07_SECRET_FILE: secretFile, L07_REPORT: reportFile,
        L08_UI_COMPANY_A: companyName, L08_UI_COMPANY_B: companyBName,
        L08_UI_DISABLED_LOGIN: negativeActors[0].login, L08_UI_NO_SCOPE_LOGIN: negativeActors[1].login,
        L08_UI_INACTIVE_LOGIN: negativeActors[2].login } });
    child.stdout.resume();
    child.stderr.resume();
    const closed = new Promise(resolvePromise => child.once('close', code => resolvePromise(code)));
    const code = await Promise.race([closed, delay(240000).then(() => 'timeout')]);
    if (code === 'timeout') { child.kill('SIGKILL'); throw new Error('PLAYWRIGHT_TIMEOUT'); }
    if (code !== 0) throw new Error(`PLAYWRIGHT_FAILED exit=${code}`);
    const report = JSON.parse(readFileSync(reportFile, 'utf8'));
    const { journeys } = validateJourneyReport(report, EXPECTED_JOURNEYS);
    await destination(passwords, target, copy);
    const afterMain = await fingerprint(passwords);
    assert.equal(afterMain, beforeMain, 'Main database changed during browser journeys');
    assert.deepEqual(await identities(passwords), beforeIdentities, 'Database identities changed during browser journeys');
    assert.deepEqual(protectedContainerSnapshot(), containers, 'Concurrent container lifecycle changes observed');
    const playwrightVersion = JSON.parse(readFileSync(playwrightPackage, 'utf8')).version;
    const documentPolicy = documentCsp(readFileSync(join(dist, 'index.html'), 'utf8'));
    writeFileSync(join(directory, `journey-${runId}.json`), `${JSON.stringify({
      version: 1, runId, database: target, copyRehearsal: copy, marker: markerText, operatorLogin, purpose: 'l08-item-13',
      journeys: journeys.length, journeyEvidence: journeys, playwright: playwrightVersion, browser: 'chromium', baseUrl: 'http://127.0.0.1:4200',
      checkedAt: new Date().toISOString(), jar: sha(readFileSync(jar)), dist: sha(readFileSync(join(dist, 'index.html'))),
      documentPolicy: sha(documentPolicy),
      mainDatabaseUnchanged: true, otherDatabasesUnchanged: true, protectedContainersUnchanged: true },
    null, 2)}\n`, { flag: 'wx', mode: 0o600 });
    console.log(`L07_UI_JOURNEYS_OK journeys=${journeys.length} database=${target}`);
    console.log(`L07_EVIDENCE tmp/l07-ui/journey-${runId}.json`);
  } finally {
    if (frontendServer) await new Promise(resolvePromise => frontendServer.close(resolvePromise));
    if (backendChild) await stop(backendChild, 'BACKEND');
    if (existsSync(secretFile)) unlinkSync(secretFile);
  }
}

async function verify(passwords, copy = false) {
  const target = copy ? COPY_DATABASE : databaseName;
  const rows = await targetRows(passwords, target);
  if (copy) {
    const expectedMarker = copyAuthorization(COPY_DATABASE);
    if (classifyTarget(rows, true, true) !== 'reusable') throw new Error('COPY_TARGET_MISSING the fixed rehearsal copy is absent');
    assert.equal(rows[0].marker, expectedMarker,
      'DATABASE_MARKER_INVALID the copy marker differs from the passed rehearsal evidence');
    verifyLiveCopyMarker(COPY_DATABASE, passwords[admin], 'L07_UI_FAILED');
  } else {
    classifyTarget(rows, rows.length === 1 ? evidenceForMarker(rows[0].marker) : false);
  }
  await destination(passwords, target, copy);
  classifyCluster(await cluster(passwords), copy);
  console.log(`L07_UI_VERIFY_OK marker=${rows[0].marker}`);
}

export async function main(args) {
  const { command, copy } = parseArguments(args);
  assert.equal(process.platform, 'win32');
  validateDatabaseName(copy ? COPY_DATABASE : databaseName, copy);
  const { passwords } = accessLocalEnvironment();
  passwords[provisioner] = ensureProvisioner(passwords);
  if (command === 'prepare') return prepare(passwords, copy);
  if (command === 'run') return run(passwords, copy);
  return verify(passwords, copy);
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main(process.argv.slice(2)).catch(error => {
    console.error(`L07_UI_FAILED ${redactSecrets(error && error.message ? error.message : error)}`);
    process.exitCode = 1;
  });
}
