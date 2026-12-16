import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
export const COPY_DATABASE = 'authority_pro_copy_rehearsal';
export const COPY_EVIDENCE_DIRECTORY = join(root, 'tmp', 'copy-rehearsal');
export const COPY_MARKER_PATTERN =
  /^copy-rehearsal-[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

function evidenceRecords(directory) {
  if (!existsSync(directory)) return [];
  return readdirSync(directory).filter(name => name.endsWith('.json')).flatMap(name => {
    try {
      const record = JSON.parse(readFileSync(join(directory, name), 'utf8'));
      return record && typeof record === 'object' ? [record] : [];
    } catch {
      return [];
    }
  });
}

/** Passed restore and migrate evidence for one rehearsal marker on the fixed copy, or null. */
export function rehearsalEvidence(marker, directory = COPY_EVIDENCE_DIRECTORY) {
  if (typeof marker !== 'string' || !COPY_MARKER_PATTERN.test(marker)) return null;
  const records = evidenceRecords(directory).filter(record => record.version === 1
    && record.marker === marker && record.target === COPY_DATABASE && record.result === 'passed');
  const restore = records.find(record => record.command === 'restore');
  const migrate = records.find(record => record.command === 'migrate');
  return restore && migrate ? { marker, restore: restore.id, migrate: migrate.id } : null;
}

/** Latest marker that carries both passed restore and passed migrate evidence, or null. */
export function currentRehearsalMarker(directory = COPY_EVIDENCE_DIRECTORY) {
  const candidates = evidenceRecords(directory)
    .filter(record => record.command === 'migrate' && record.result === 'passed' && record.target === COPY_DATABASE)
    .sort((left, right) => String(right.at ?? '').localeCompare(String(left.at ?? '')));
  for (const candidate of candidates) {
    if (rehearsalEvidence(candidate.marker, directory)) return candidate.marker;
  }
  return null;
}

export function copyAuthorization(database, directory = COPY_EVIDENCE_DIRECTORY) {
  if (database !== COPY_DATABASE) return null;
  const marker = currentRehearsalMarker(directory);
  assert.ok(marker, 'COPY_REHEARSAL_EVIDENCE_MISSING no passed restore and migrate evidence authorizes the copy');
  return marker;
}

/** Eligibility: the fixed base list, or the copy only when passed rehearsal evidence exists. */
export function assertEligibleDatabase(database, eligible, code, directory = COPY_EVIDENCE_DIRECTORY) {
  if (Array.isArray(eligible) && eligible.includes(database)) return database;
  if (database === COPY_DATABASE) {
    copyAuthorization(database, directory);
    return database;
  }
  throw new Error(`${code} ${String(database ?? 'missing').slice(0, 64)} is not an eligible qualification database`);
}

const shellScript = 'unset PGPASSWORD PGSERVICE PGSERVICEFILE PGHOSTADDR; IFS= read -r PGPASSWORD; '
  + 'export PGPASSWORD; exec "$@"';
const markerQuery = `SET default_transaction_read_only = on;
SELECT COALESCE(shobj_description(oid, 'pg_database'), '') FROM pg_database WHERE datname = '${COPY_DATABASE}';`;

/** Read-only live marker check through the dedicated container; no password is printed or stored. */
export function verifyLiveCopyMarker(database, password, code, directory = COPY_EVIDENCE_DIRECTORY) {
  const expected = copyAuthorization(database, directory);
  if (!expected) return null;
  assert.ok(typeof password === 'string' && password.length >= 32, `${code} the operator password is missing from the store`);
  const environment = { ...process.env };
  for (const key of ['PGPASSWORD', 'PGSERVICE', 'PGSERVICEFILE', 'PSQLRC', 'PGOPTIONS']) delete environment[key];
  const input = Buffer.concat([Buffer.from(`${password}\n`), Buffer.from(markerQuery)]);
  let actual;
  try {
    const result = spawnSync('docker', ['exec', '-i', '--env', 'PGPASSFILE=/nonexistent-authority-pro-password-file',
      'authority-pro-postgres', 'sh', '-c', shellScript, 'sh', 'psql', '--no-psqlrc', '--no-password',
      '--host=127.0.0.1', '--port=5432', '--username=authority_pro_operator', `--dbname=postgres`,
      '--set=ON_ERROR_STOP=1', '--set=VERBOSITY=sqlstate', '--quiet', '--tuples-only', '--no-align'],
    { cwd: root, env: environment, input, windowsHide: true, timeout: 30000, maxBuffer: 64 * 1024 });
    assert.ok(!result.error && result.status === 0, `${code} copy marker check failed; raw output withheld`);
    actual = result.stdout.toString('utf8').trim();
  } finally {
    input.fill(0);
  }
  assert.equal(actual, expected, `${code} copy rehearsal marker differs from the passed evidence`);
  return expected;
}
