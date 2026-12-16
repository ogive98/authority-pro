import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { createHash, randomUUID } from 'node:crypto';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import pg from 'pg';
import { accessLocalEnvironment } from './local-environment.mjs';
import { ELIGIBLE_DATABASES, enumerationStatement } from './audit-retention.mjs';
import { COPY_DATABASE, COPY_EVIDENCE_DIRECTORY, assertEligibleDatabase, currentRehearsalMarker,
  verifyLiveCopyMarker } from './copy-target.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const evidenceDirectory = join(root, 'tmp', 'audit-integrity');
const container = 'authority-pro-postgres';
const role = 'authority_pro_migrator';
const activationKey = 'AUTHORITY_PRO_AUDIT_INTEGRITY';
const activationValue = 'execute';

// ADR-0024 slice B: unkeyed anchored digests detect alteration from anchor to anchor.
export const FAMILIES = Object.freeze(['tenant_records', 'control_plane_records']);
const INSTANT = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/;
const DIGEST = /^[0-9a-f]{64}$/;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const ACTOR = '00000000-0000-0000-0000-000000000000';
const SNAPSHOT = /^[0-9A-Fa-f]{8}-[0-9A-Fa-f]{8}-[0-9]+$/;
export const SERIALIZATION = 'jsonb-array-v1';

export function snapshotStatement(statement, snapshot) {
  assert.match(String(snapshot), SNAPSHOT, 'DATABASE_SNAPSHOT_INVALID');
  return 'BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY; '
    + `SET TRANSACTION SNAPSHOT '${snapshot}'; ${statement}; COMMIT;`;
}

export async function withDatabaseSnapshot(connection, work) {
  let connectionFailed = false;
  connection.on('error', () => { connectionFailed = true; });
  try {
    await connection.connect();
    await connection.query('BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY');
    const { rows } = await connection.query('SELECT pg_export_snapshot() AS snapshot');
    const snapshot = rows[0]?.snapshot;
    assert.match(String(snapshot), SNAPSHOT, 'DATABASE_SNAPSHOT_INVALID');
    const result = await work(snapshot);
    assert.ok(!connectionFailed, 'DATABASE_SNAPSHOT_LOST');
    await connection.query('COMMIT');
    return result;
  } finally {
    await connection.end();
  }
}

export function parseArguments(args, now = new Date(), evidenceDirectory = COPY_EVIDENCE_DIRECTORY) {
  assert.ok(Array.isArray(args), 'Arguments must be an array');
  const [command, ...rest] = args;
  assert.ok(command === 'anchor' || command === 'verify',
    'AUDIT_INTEGRITY_REFUSED choose anchor or verify');
  const parsed = { command, execute: false };
  for (let index = 0; index < rest.length; index++) {
    const flag = rest[index];
    if (flag === '--database') {
      assert.equal(parsed.database, undefined, '--database is given once');
      assert.ok(rest[index + 1] !== undefined, '--database requires a value');
      parsed.database = rest[++index];
    } else if (flag === '--window-start') {
      assert.equal(parsed.windowStart, undefined, '--window-start is given once');
      assert.ok(rest[index + 1] !== undefined, '--window-start requires a value');
      parsed.windowStart = rest[++index];
    } else if (flag === '--window-end') {
      assert.equal(parsed.windowEnd, undefined, '--window-end is given once');
      assert.ok(rest[index + 1] !== undefined, '--window-end requires a value');
      parsed.windowEnd = rest[++index];
    } else if (flag === '--anchor') {
      assert.equal(command, 'verify', 'AUDIT_INTEGRITY_REFUSED --anchor is only accepted by verify');
      assert.equal(parsed.anchor, undefined, '--anchor is given once');
      assert.ok(rest[index + 1] !== undefined, '--anchor requires a value');
      parsed.anchor = rest[++index];
    } else if (flag === '--execute') {
      assert.equal(command, 'anchor', 'AUDIT_INTEGRITY_REFUSED --execute is only accepted by anchor');
      assert.equal(parsed.execute, false, '--execute is given once');
      parsed.execute = true;
    } else {
      throw new Error(`Unexpected integrity argument ${String(flag).slice(0, 40)}`);
    }
  }
  assert.ok(typeof parsed.database === 'string',
    'Choose --database with an eligible qualification database');
  assertEligibleDatabase(parsed.database, ELIGIBLE_DATABASES, 'AUDIT_INTEGRITY_REFUSED', evidenceDirectory);
  assert.ok(windowIsValid(parsed.windowStart, parsed.windowEnd),
    'AUDIT_INTEGRITY_REFUSED the window needs two ordered millisecond instants');
  assert.ok(Date.parse(parsed.windowEnd) <= now.getTime(),
    'AUDIT_INTEGRITY_REFUSED the window must be closed before the run');
  if (command === 'verify') {
    assert.ok(typeof parsed.anchor === 'string', 'AUDIT_INTEGRITY_REFUSED verify needs --anchor');
  }
  return parsed;
}

export function requireActivation(execute, environment = process.env) {
  if (!execute) return false;
  assert.ok(environment[activationKey] === activationValue,
    `AUDIT_INTEGRITY_DISABLED set ${activationKey}=${activationValue} to activate; no anchor was written`);
  return true;
}

export function windowIsValid(start, end) {
  if (typeof start !== 'string' || typeof end !== 'string') return false;
  if (!INSTANT.test(start) || !INSTANT.test(end)) return false;
  const first = Date.parse(start);
  const last = Date.parse(end);
  return Number.isFinite(first) && Number.isFinite(last) && first < last
    && new Date(first).toISOString() === start && new Date(last).toISOString() === end;
}

function requireFamily(family) {
  assert.ok(FAMILIES.includes(family), 'Only audit families can be anchored');
}

// JSON preserves field boundaries and escapes row separators even in privileged writes.
export function canonicalRowsStatement(family, windowStart, windowEnd, tenant, snapshot) {
  requireFamily(family);
  assert.ok(windowIsValid(windowStart, windowEnd), 'The window needs two ordered millisecond instants');
  if (family === 'tenant_records') assert.match(String(tenant), UUID, 'Tenant scope must be a uuid');
  const context = family === 'tenant_records'
    ? `SET LOCAL app.tenant_id = '${tenant}'; SET LOCAL app.user_id = '${ACTOR}'; `
    : '';
  const filter = family === 'tenant_records' ? `AND tenant_id = '${tenant}' ` : '';
  const scope = family === 'tenant_records' ? ', tenant_id, company_id, site_id' : '';
  const line = "jsonb_build_array(record_id, to_char(occurred_at AT TIME ZONE 'UTC', "
    + "'YYYY-MM-DD\"T\"HH24:MI:SS.US\"Z\"'), action_code, action_version, "
    + 'actor_id, actor_kind, target_type, target_id, operation_id, correlation_id, '
    + `schema_version, metadata, outcome${scope})::text`;
  const statement = `SET LOCAL ROLE authority_pro_owner; ${context}SELECT '${family}' || '|' || ${line} `
    + `FROM audit.${family} WHERE occurred_at >= '${windowStart}' AND occurred_at < '${windowEnd}' `
    + `${filter}ORDER BY occurred_at, record_id`;
  return snapshotStatement(statement, snapshot);
}

export function canonicalLines(runSql, windowStart, windowEnd, snapshot) {
  assert.equal(typeof runSql, 'function', 'A SQL runner is required');
  assert.ok(windowIsValid(windowStart, windowEnd), 'The window needs two ordered millisecond instants');
  const lines = [];
  const identifiers = runSql(snapshotStatement(enumerationStatement(), snapshot), 30000)
    .split(/\r?\n/).filter(Boolean);
  for (const tenant of identifiers) {
    assert.match(tenant, UUID, 'AUDIT_INTEGRITY_REFUSED tenant enumeration returned an unexpected identifier');
    lines.push(...runSql(canonicalRowsStatement('tenant_records', windowStart, windowEnd, tenant, snapshot))
      .split(/\r?\n/).filter(Boolean));
  }
  lines.push(...runSql(canonicalRowsStatement('control_plane_records', windowStart, windowEnd, undefined, snapshot))
    .split(/\r?\n/).filter(Boolean));
  return { lines, tenantCount: identifiers.length };
}

export function digestLines(lines) {
  assert.ok(Array.isArray(lines), 'Digest input must be an array of canonical lines');
  return createHash('sha256').update(lines.join('\n')).digest('hex');
}

export function anchorStatement(runId, digest, rowCount, windowStart, windowEnd) {
  assert.match(String(runId), UUID, 'Run identity must be a uuid');
  assert.match(String(digest), DIGEST, 'Digest must be a lowercase sha256');
  assert.ok(Number.isSafeInteger(rowCount) && rowCount >= 0, 'Row count must be a non-negative integer');
  assert.ok(windowIsValid(windowStart, windowEnd), 'The window needs two ordered millisecond instants');
  const metadata = JSON.stringify({ digest, rowCount, windowStart, windowEnd });
  return `BEGIN; SET LOCAL ROLE authority_pro_owner; `
    + 'INSERT INTO audit.control_plane_records (record_id, action_code, action_version, actor_id, '
    + 'actor_kind, target_type, target_id, operation_id, correlation_id, schema_version, metadata) '
    + `VALUES ('${runId}', 'audit.integrity.anchored', 1, '${ACTOR}', 'service', `
    + `'integrity', '${runId}', '${runId}', NULL, 2, '${metadata}'::jsonb); COMMIT;`;
}

export function parseAnchorEvidence(text, evidenceDirectory = COPY_EVIDENCE_DIRECTORY) {
  let parsed;
  try {
    parsed = JSON.parse(text);
  } catch {
    throw new Error('AUDIT_INTEGRITY_REFUSED the anchor file is not JSON');
  }
  assert.ok(parsed && typeof parsed === 'object', 'AUDIT_INTEGRITY_REFUSED the anchor file is empty');
  assert.ok(parsed.version === 2, 'AUDIT_INTEGRITY_REFUSED unsupported anchor version');
  assert.ok(parsed.serialization === SERIALIZATION, 'AUDIT_INTEGRITY_REFUSED unsupported anchor serialization');
  assert.ok(parsed.command === 'anchor', 'AUDIT_INTEGRITY_REFUSED the reference must be an anchor');
  const eligible = ELIGIBLE_DATABASES.includes(parsed.database)
    || (parsed.database === COPY_DATABASE && currentRehearsalMarker(evidenceDirectory) !== null);
  assert.ok(eligible, 'AUDIT_INTEGRITY_REFUSED invalid anchor database');
  assert.match(String(parsed.digest), DIGEST, 'AUDIT_INTEGRITY_REFUSED the anchor digest is invalid');
  assert.ok(Number.isSafeInteger(parsed.rowCount) && parsed.rowCount >= 0,
    'AUDIT_INTEGRITY_REFUSED the anchor row count is invalid');
  assert.ok(windowIsValid(parsed.windowStart, parsed.windowEnd),
    'AUDIT_INTEGRITY_REFUSED the anchor window is invalid');
  return {
    database: parsed.database,
    digest: parsed.digest,
    rowCount: parsed.rowCount,
    windowStart: parsed.windowStart,
    windowEnd: parsed.windowEnd,
  };
}

export function compareAnchor(reference, current) {
  assert.ok(reference && typeof reference === 'object', 'Reference anchor is required');
  assert.ok(current && typeof current === 'object', 'Recomputed anchor is required');
  const fields = ['database', 'digest', 'rowCount', 'windowStart', 'windowEnd'];
  const drifts = fields.filter(field => reference[field] !== current[field]);
  return { equal: drifts.length === 0, drifts };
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
    { cwd: root, env: environment(), input, windowsHide: true, timeout, maxBuffer: 8 * 1024 * 1024 });
    if (result.error || result.status !== 0) throw new Error('AUDIT_INTEGRITY_SQL_FAILED raw output withheld');
    return result.stdout.toString('utf8').trim();
  } finally {
    input.fill(0);
  }
}

async function main(args) {
  const parsed = parseArguments(args);
  const active = parsed.command === 'anchor' ? requireActivation(parsed.execute) : false;
  const reference = parsed.command === 'verify'
    ? parseAnchorEvidence(readFileSync(parsed.anchor, 'utf8')) : null;
  if (reference) {
    assert.ok(reference.database === parsed.database, 'AUDIT_INTEGRITY_REFUSED anchor database mismatch');
    assert.equal(reference.windowStart, parsed.windowStart, 'AUDIT_INTEGRITY_REFUSED anchor window mismatch');
    assert.equal(reference.windowEnd, parsed.windowEnd, 'AUDIT_INTEGRITY_REFUSED anchor window mismatch');
  }
  const { passwords } = accessLocalEnvironment();
  if (parsed.database === COPY_DATABASE) {
    verifyLiveCopyMarker(COPY_DATABASE, passwords.authority_pro_operator, 'AUDIT_INTEGRITY_REFUSED');
  }
  const password = passwords[role];
  assert.ok(typeof password === 'string' && password.length >= 32, 'The migrator password is missing from the store');
  const runId = randomUUID();
  const runSql = (text, timeout) => psql(password, parsed.database, text, timeout);
  const connection = new pg.Client({
    host: '127.0.0.1', port: 5434, database: parsed.database, user: role, password, ssl: false,
    application_name: 'authority-pro-audit-integrity', connectionTimeoutMillis: 5000, query_timeout: 15000,
    options: '-c statement_timeout=15000 -c idle_in_transaction_session_timeout=300000 -c search_path=pg_catalog',
  });
  const { lines, tenantCount } = await withDatabaseSnapshot(connection, snapshot =>
    canonicalLines(runSql, parsed.windowStart, parsed.windowEnd, snapshot));
  const families = {};
  for (const family of FAMILIES) {
    const familyLines = lines.filter(line => line.startsWith(`${family}|`));
    families[family] = { digest: digestLines(familyLines), rowCount: familyLines.length };
  }
  const digest = digestLines(lines);
  const rowCount = lines.length;
  let equal = null;
  if (reference) {
    equal = compareAnchor(reference, {
      database: parsed.database, digest, rowCount, windowStart: parsed.windowStart, windowEnd: parsed.windowEnd,
    }).equal;
  }
  if (active) {
    psql(password, parsed.database,
      anchorStatement(runId, digest, rowCount, parsed.windowStart, parsed.windowEnd), 30000);
  }
  mkdirSync(evidenceDirectory, { recursive: true, mode: 0o700 });
  const evidence = {
    version: 2, serialization: SERIALIZATION, runId, command: parsed.command, database: parsed.database,
    windowStart: parsed.windowStart, windowEnd: parsed.windowEnd,
    digest, rowCount, tenantCount, families, executed: active, tiedToAuditRecord: active,
    auditRecord: active ? runId : null, equal,
    createdAt: new Date().toISOString(),
  };
  writeFileSync(join(evidenceDirectory, `run-${runId}.json`),
    `${JSON.stringify(evidence, null, 2)}\n`, { flag: 'wx', mode: 0o600 });
  if (parsed.command === 'anchor') {
    console.log(`${active ? 'AUDIT_INTEGRITY_ANCHORED' : 'AUDIT_INTEGRITY_DRY_RUN'} `
      + `database=${parsed.database} rows=${rowCount} digest=${digest}`);
  } else if (equal) {
    console.log(`AUDIT_INTEGRITY_MATCH database=${parsed.database} rows=${rowCount} digest=${digest}`);
  } else {
    console.log(`AUDIT_INTEGRITY_DRIFT database=${parsed.database} rows=${rowCount} digest=${digest}`);
    process.exitCode = 2;
  }
  console.log(`AUDIT_INTEGRITY_EVIDENCE tmp/audit-integrity/run-${runId}.json`);
  return evidence;
}

if (process.argv[1] && pathToFileURL(process.argv[1]).href === import.meta.url) {
  main(process.argv.slice(2)).catch(error => {
    console.error(error instanceof assert.AssertionError || /^AUDIT_INTEGRITY_/.test(error.message)
      ? error.message : 'AUDIT_INTEGRITY_REFUSED no anchor was written');
    process.exitCode = 2;
  });
}
