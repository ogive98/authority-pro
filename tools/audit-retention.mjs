import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { accessLocalEnvironment } from './local-environment.mjs';
import { COPY_DATABASE, COPY_EVIDENCE_DIRECTORY, assertEligibleDatabase, verifyLiveCopyMarker } from './copy-target.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const evidenceDirectory = join(root, 'tmp', 'audit-retention');
const container = 'authority-pro-postgres';
const role = 'authority_pro_migrator';
const activationKey = 'AUTHORITY_PRO_AUDIT_RETENTION';
const activationValue = 'execute';

// U-04 / ADR-0018: owner decision fixed the retention window at 90 days.
export const RETENTION_DAYS = 90;
export const ELIGIBLE_DATABASES = Object.freeze([
  'authority_pro_l04_audit_test',
  'authority_pro_l05_identity_test',
  'authority_pro_l06_inventory_test',
  'authority_pro_l07_ui_test',
]);
export const AUDIT_TABLES = Object.freeze(['tenant_records', 'control_plane_records', 'security_attempts']);

// Row security is forced on tenant_records and its policy needs a tenant and a
// user context even for maintenance, so retention works one known tenant at a time.
const scope = (tenant) => `SET LOCAL ROLE authority_pro_owner; `
  + `SET LOCAL app.tenant_id = '${tenant}'; `
  + `SET LOCAL app.user_id = '00000000-0000-0000-0000-000000000000'; `;

export function parseArguments(args, evidenceDirectory = COPY_EVIDENCE_DIRECTORY) {
  assert.ok(Array.isArray(args), 'Arguments must be an array');
  const parsed = { execute: false };
  for (let index = 0; index < args.length; index++) {
    const flag = args[index];
    if (flag === '--execute') {
      assert.equal(parsed.execute, false, '--execute is given once');
      parsed.execute = true;
    } else if (flag === '--database') {
      assert.equal(parsed.database, undefined, '--database is given once');
      assert.ok(args[index + 1] !== undefined, '--database requires a value');
      parsed.database = args[++index];
    } else {
      throw new Error(`Unexpected retention argument ${String(flag).slice(0, 40)}`);
    }
  }
  assert.ok(typeof parsed.database === 'string', 'Choose --database with an eligible qualification database');
  assertEligibleDatabase(parsed.database, ELIGIBLE_DATABASES, 'AUDIT_RETENTION_REFUSED', evidenceDirectory);
  return parsed;
}

export function requireActivation(execute, environment = process.env) {
  if (!execute) return false;
  assert.equal(environment[activationKey], activationValue,
    `AUDIT_RETENTION_DISABLED set ${activationKey}=${activationValue} to activate; no row was removed`);
  return true;
}

export function cutoffExpression(days = RETENTION_DAYS) {
  assert.ok(Number.isInteger(days) && days >= 1 && days <= 3650, 'Retention window must be one day to ten years');
  return `now() - interval '${days} days'`;
}

export function countStatement(table) {
  assert.ok(AUDIT_TABLES.includes(table), 'Only audit tables can be counted');
  return `SELECT count(*) FROM audit.${table} WHERE occurred_at < ${cutoffExpression()}`;
}

// V9 grants the maintenance identity the tenant identifier column only, so enumeration
// never reveals a tenant label and every purge still runs under the owner policy. V10
// extends the same identifier-only enumeration to audit rows whose tenant was deleted;
// without it those rows would never be counted or purged.
export function enumerationStatement() {
  return 'SELECT tenant_id FROM tenancy.tenants UNION '
    + 'SELECT tenant_id FROM audit.tenant_records ORDER BY tenant_id;';
}

export function orphanCountStatement() {
  return 'SELECT count(*) FROM (SELECT tenant_id FROM audit.tenant_records '
    + 'EXCEPT SELECT tenant_id FROM tenancy.tenants) orphan;';
}

// The maintenance identity holds no audit grant of its own; the owner role reads globally.
export function globalCountStatement(table) {
  assert.ok(table === 'control_plane_records' || table === 'security_attempts', 'Only unscoped audit tables count globally');
  return `BEGIN; SET LOCAL ROLE authority_pro_owner; ${countStatement(table)}; COMMIT;`;
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const ISO_INSTANT = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/;

function purgeInto(table, tenant) {
  assert.ok(AUDIT_TABLES.includes(table), 'Only audit tables can be purged');
  let tenantClause = '';
  if (table === 'tenant_records') {
    assert.match(String(tenant), UUID, 'Tenant scope must be a uuid');
    tenantClause = `tenant_id = '${tenant}' AND `;
  }
  return `WITH removed AS (DELETE FROM audit.${table} WHERE ${tenantClause}`
    + `occurred_at < ${cutoffExpression()} RETURNING 1) `
    + `INSERT INTO retention_purged (table_name, removed) SELECT '${table}', count(*) FROM removed `
    + 'ON CONFLICT (table_name) DO UPDATE SET removed = retention_purged.removed + EXCLUDED.removed;';
}

// All deletions and their durable retention proof commit or roll back together. A failed
// evidence insert cannot leave an activated run with unproven destructive completion.
export function retentionTransaction(runId, windowStart, windowEnd, tenantList) {
  assert.match(String(runId), UUID, 'Run identity must be a uuid');
  assert.match(String(windowStart), ISO_INSTANT, 'Window start must be an instant');
  assert.match(String(windowEnd), ISO_INSTANT, 'Window end must be an instant');
  assert.ok(Array.isArray(tenantList), 'Tenant list must be an array');
  const uniqueTenants = new Set();
  for (const tenant of tenantList) {
    assert.match(String(tenant), UUID, 'Tenant scope must be a uuid');
    assert.ok(!uniqueTenants.has(tenant), 'Tenant scope must be unique');
    uniqueTenants.add(tenant);
  }
  const statements = [
    'BEGIN;',
    'SET LOCAL ROLE authority_pro_owner;',
    'CREATE TEMP TABLE retention_purged (table_name text PRIMARY KEY, removed bigint NOT NULL) ON COMMIT DROP;',
  ];
  for (const tenant of tenantList) {
    statements.push(scope(tenant), purgeInto('tenant_records', tenant));
  }
  for (const table of ['control_plane_records', 'security_attempts']) {
    statements.push(purgeInto(table));
  }
  statements.push(
    'INSERT INTO audit.control_plane_records (record_id, action_code, action_version, actor_id, '
      + 'actor_kind, target_type, target_id, operation_id, correlation_id, schema_version, metadata) '
      + `SELECT '${runId}', 'audit.retention.executed', 1, `
      + "'00000000-0000-0000-0000-000000000000', 'service', 'retention', "
      + `'${runId}', '${runId}', NULL, 2, `
      + "jsonb_build_object('policyRevision', 1, "
      + `'windowStart', '${windowStart}', 'windowEnd', '${windowEnd}', `
      + "'removedCount', (SELECT coalesce(sum(removed), 0) FROM retention_purged));",
    'SELECT table_name, removed FROM retention_purged ORDER BY table_name;',
    'COMMIT;');
  return statements.join('\n');
}

export function parseDeletedCounts(text) {
  const deleted = Object.fromEntries(AUDIT_TABLES.map(table => [table, 0]));
  const seen = new Set();
  for (const raw of String(text).split(/\r?\n/)) {
    const match = /^(tenant_records|control_plane_records|security_attempts)\|(\d+)$/.exec(raw.trim());
    if (!match) continue;
    assert.ok(!seen.has(match[1]), 'AUDIT_RETENTION_SQL_FAILED duplicate purge result');
    const removed = Number(match[2]);
    assert.ok(Number.isSafeInteger(removed), 'AUDIT_RETENTION_SQL_FAILED invalid purge count');
    seen.add(match[1]);
    deleted[match[1]] = removed;
  }
  assert.equal(seen.size, AUDIT_TABLES.length, 'AUDIT_RETENTION_SQL_FAILED purge result missing');
  return deleted;
}

function environment() {
  const result = { ...process.env };
  for (const key of ['PGPASSWORD', 'PGSERVICE', 'PGSERVICEFILE', 'PSQLRC', 'PGOPTIONS']) delete result[key];
  return result;
}

const shellScript = 'unset PGPASSWORD PGSERVICE PGSERVICEFILE PGHOSTADDR; IFS= read -r PGPASSWORD; '
  + 'export PGPASSWORD; exec "$@"';

function psql(password, database, text, timeout = 60000) {
  assert.ok([...ELIGIBLE_DATABASES, COPY_DATABASE, 'postgres'].includes(database), 'Unknown project database');
  const input = Buffer.concat([Buffer.from(`${password}\n`), Buffer.from(text)]);
  try {
    const result = spawnSync('docker', ['exec', '-i', '--env', 'PGPASSFILE=/nonexistent-authority-pro-password-file',
      container, 'sh', '-c', shellScript, 'sh', 'psql', '--no-psqlrc', '--no-password',
      '--host=127.0.0.1', '--port=5432', `--username=${role}`, `--dbname=${database}`,
      '--set=ON_ERROR_STOP=1', '--set=VERBOSITY=sqlstate', '--quiet', '--tuples-only', '--no-align'],
    { cwd: root, env: environment(), input, windowsHide: true, timeout, maxBuffer: 1024 * 1024 });
    if (result.error || result.status !== 0) throw new Error('AUDIT_RETENTION_SQL_FAILED raw output withheld');
    return result.stdout.toString('utf8').trim();
  } finally {
    input.fill(0);
  }
}

function tenants(password, database) {
  const rows = psql(password, database, enumerationStatement(), 30000);
  const identifiers = rows ? rows.split(/\r?\n/) : [];
  for (const identifier of identifiers) {
    assert.match(identifier, /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/,
      'AUDIT_RETENTION_REFUSED tenant enumeration returned an unexpected identifier');
  }
  return identifiers;
}

function lastNumber(text) {
  const line = String(text).split(/\r?\n/).map(value => value.trim()).reverse().find(value => /^\d+$/.test(value));
  if (line === undefined) throw new Error('AUDIT_RETENTION_SQL_FAILED numeric result missing');
  return Number(line);
}

function count(password, database, table, tenant) {
  const text = table === 'tenant_records'
    ? `BEGIN; ${scope(tenant)} ${countStatement(table)}; COMMIT;`
    : globalCountStatement(table);
  return lastNumber(psql(password, database, text));
}

async function main(args) {
  const parsed = parseArguments(args);
  const active = requireActivation(parsed.execute);
  const { passwords } = accessLocalEnvironment();
  if (parsed.database === COPY_DATABASE) {
    verifyLiveCopyMarker(COPY_DATABASE, passwords.authority_pro_operator, 'AUDIT_RETENTION_REFUSED');
  }
  const password = passwords[role];
  assert.ok(typeof password === 'string' && password.length >= 32, 'The migrator password is missing from the store');
  const runId = randomUUID();
  const observed = { tenant_records: 0, control_plane_records: 0, security_attempts: 0 };
  let deleted = { tenant_records: 0, control_plane_records: 0, security_attempts: 0 };
  const tenantList = tenants(password, parsed.database);
  const orphanTenants = lastNumber(psql(password, parsed.database, orphanCountStatement(), 30000));
  for (const table of AUDIT_TABLES) {
    if (table === 'tenant_records') {
      for (const tenant of tenantList) {
        observed.tenant_records += count(password, parsed.database, table, tenant);
      }
    } else {
      observed[table] = count(password, parsed.database, table);
    }
  }
  const windowEnd = new Date();
  const windowStart = new Date(windowEnd.getTime() - RETENTION_DAYS * 24 * 60 * 60 * 1000);
  let committed = false;
  if (active) {
    try {
      deleted = parseDeletedCounts(psql(password, parsed.database,
        retentionTransaction(runId, windowStart.toISOString(), windowEnd.toISOString(), tenantList), 120000));
      committed = true;
    } catch (error) {
      error.outcome = 'UNCONFIRMED';
      error.runId = runId;
      throw error;
    }
  }
  const evidence = {
    version: 1, runId, database: parsed.database, retentionDays: RETENTION_DAYS,
    executed: active, tenants: tenantList.length, orphanTenants, observed, deleted, databaseRetained: true,
    auditRecord: active ? runId : null,
    createdAt: new Date().toISOString(),
  };
  try {
    mkdirSync(evidenceDirectory, { recursive: true, mode: 0o700 });
    writeFileSync(join(evidenceDirectory, `run-${runId}.json`),
      `${JSON.stringify(evidence, null, 2)}\n`, { flag: 'wx', mode: 0o600 });
  } catch (error) {
    if (!committed) throw error;
    console.error(`AUDIT_RETENTION_EVIDENCE_FILE_FAILED run=${runId} transaction committed; `
      + 'durable audit record exists; evidence file not written');
    process.exitCode = 2;
    return evidence;
  }
  const counts = `tenants=${tenantList.length} orphans=${orphanTenants} observed=${Object.values(observed).join('/')}`;
  if (!active) {
    console.log(`AUDIT_RETENTION_DRY_RUN database=${parsed.database} days=${RETENTION_DAYS} ${counts}`);
  } else {
    console.log(`AUDIT_RETENTION_OK database=${parsed.database} days=${RETENTION_DAYS} ${counts} `
      + `deleted=${Object.values(deleted).join('/')} audit=${runId}`);
  }
  console.log(`AUDIT_RETENTION_EVIDENCE tmp/audit-retention/run-${runId}.json`);
  return evidence;
}

if (process.argv[1] && pathToFileURL(process.argv[1]).href === import.meta.url) {
  main(process.argv.slice(2)).catch(error => {
    if (error.outcome === 'UNCONFIRMED') {
      console.error(`AUDIT_RETENTION_OUTCOME_UNCONFIRMED run=${error.runId} `
        + 'no success claimed; verify the audit record and purge results before retry');
    } else {
      console.error(error instanceof assert.AssertionError || /^AUDIT_RETENTION_/.test(error.message)
        ? error.message : 'AUDIT_RETENTION_REFUSED no row was removed');
    }
    process.exitCode = 2;
  });
}
