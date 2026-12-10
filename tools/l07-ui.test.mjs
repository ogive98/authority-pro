import assert from 'node:assert/strict';
import { test } from 'node:test';
import {
  EXPECTED_JOURNEYS, classifyCluster, classifyTarget, collectJourneys, forbiddenEnvironmentKeys, guardMemory,
  redactSecrets, requireFreshArtifact, validateDatabaseName, validateJourneyReport, validateOperatorLogin,
  validateSecretLines,
} from './l07-ui.mjs';

const marker = 'l07-ui-6f1d6d47-6a4a-4f4d-9c8e-6c3f8f2b1a01';
const secret = 'a'.repeat(43);
const owner = 'authority_pro_owner';

test('only the dedicated disposable database may be selected', () => {
  assert.equal(validateDatabaseName('authority_pro_l07_ui_test'), 'authority_pro_l07_ui_test');
  for (const name of ['authority_pro', 'authority_pro_l05_identity_test', 'authority_pro_l03_app_test', '']) {
    assert.throws(() => validateDatabaseName(name), /DATABASE_SELECTION_INVALID/);
  }
});

test('operator login is bounded to the documented shape', () => {
  assert.equal(validateOperatorLogin('l07-ui-operator'), 'l07-ui-operator');
  for (const login of ['L07-Operator', 'a', 'l07 ui operator', '']) {
    assert.throws(() => validateOperatorLogin(login), /OPERATOR_LOGIN_INVALID/);
  }
});

test('exactly three secret lines with the shared shape are accepted', () => {
  assert.deepEqual(validateSecretLines([secret, 'l07-ui-operator', secret]), [secret, 'l07-ui-operator', secret]);
  assert.throws(() => validateSecretLines([secret, secret]), /SECRET_LINES_INVALID/);
  assert.throws(() => validateSecretLines([secret, secret, secret, secret]), /SECRET_LINES_INVALID/);
  assert.throws(() => validateSecretLines([secret, 'l07-ui-operator', 'short']), /SECRET_STRENGTH_INVALID/);
});

test('the 640 MiB memory floor can never be bypassed', () => {
  assert.throws(() => guardMemory(100 * 1024 * 1024), /MEMORY_GUARD_REFUSED/);
  assert.equal(guardMemory(700 * 1024 * 1024), 700 * 1024 * 1024);
  assert.throws(() => guardMemory(100 * 1024 * 1024, 1));
  assert.throws(() => guardMemory(Number.NaN), /MEMORY_GUARD_REFUSED/);
});

test('target classification refuses foreign, unproven or duplicated drafts', () => {
  assert.equal(classifyTarget([], false), 'absent');
  assert.equal(classifyTarget([{ db_owner: owner, marker }], true), 'reusable');
  assert.throws(() => classifyTarget([{ db_owner: owner, marker: 'l05-identity-x' }], true), /DATABASE_MARKER_INVALID/);
  assert.throws(() => classifyTarget([{ db_owner: 'authority_pro_operator', marker }], true), /DATABASE_MARKER_INVALID/);
  assert.throws(() => classifyTarget([{ db_owner: owner, marker }], false), /DATABASE_REUSE_UNAUTHORIZED/);
  assert.throws(() => classifyTarget([{ db_owner: owner, marker }, { db_owner: owner, marker }], true), /DATABASE_MARKER_INVALID/);
});

test('cluster classification accepts retained evidence databases and refuses unknown ones', () => {
  assert.equal(classifyCluster(['postgres', 'template0', 'template1', 'authority_pro']), 'clean');
  assert.equal(classifyCluster(['postgres', 'authority_pro', 'authority_pro_l07_ui_test']), 'clean');
  assert.equal(classifyCluster(['postgres', 'authority_pro', 'authority_pro_l03_app_test', 'authority_pro_l03_app_restore',
    'authority_pro_l03_probe', 'authority_pro_l03_restore', 'authority_pro_l04_audit_test',
    'authority_pro_l05_identity_test', 'authority_pro_l06_inventory_test']), 'clean');
  assert.throws(() => classifyCluster(['postgres', 'authority_pro', 'authority_pro_rogue']), /DATABASE_COLLISION/);
  assert.throws(() => classifyCluster(['postgres', 'authority_pro_l07_ui_test']), /MAIN_DATABASE_MISSING/);
});

test('environment inspection exposes every forbidden override', () => {
  assert.deepEqual(forbiddenEnvironmentKeys({ PATH: 'x', AUTHORITY_PRO_MODE: 'run', AUTHORITY_PRO_DATABASE: 'y' }), []);
  assert.deepEqual(forbiddenEnvironmentKeys({ PATH: 'x', AUTHORITY_PRO_SECRET: 's', SPRING_PROFILES_ACTIVE: 'p',
    COMPOSE_PROJECT_NAME: 'c', PGPASSWORD: 'p' }).sort(), ['AUTHORITY_PRO_SECRET', 'COMPOSE_PROJECT_NAME', 'PGPASSWORD', 'SPRING_PROFILES_ACTIVE']);
});

test('secret material is redacted from failure output', () => {
  assert.doesNotMatch(redactSecrets(`failed for ${secret}`), new RegExp(secret));
  assert.match(redactSecrets(`failed for ${secret}`), /<redacted>/);
  assert.equal(redactSecrets('failed for short-token'), 'failed for short-token');
  assert.equal(redactSecrets('database authority_pro_l07_ui_test exists'), 'database authority_pro_l07_ui_test exists');
  assert.equal(redactSecrets('PACKAGED_MIGRATE_LOCAL_UNEXPECTED'), 'PACKAGED_MIGRATE_LOCAL_UNEXPECTED');
  assert.equal(redactSecrets(`marker ${marker}`), `marker ${marker}`);
  assert.match(redactSecrets(`${marker} ${secret}`), /^l07-ui-\S+ <redacted>$/);
});

test('stale or missing artifacts are refused', () => {
  assert.equal(requireFreshArtifact(200, 100, 'backend jar'), 200);
  assert.throws(() => requireFreshArtifact(100, 200, 'backend jar'), /ARTIFACT_STALE/);
  assert.throws(() => requireFreshArtifact(Number.NaN, 200, 'backend jar'), /ARTIFACT_MISSING/);
});

const digest = 'b'.repeat(64);
const journeyTitles = Array.from({ length: EXPECTED_JOURNEYS }, (_, index) => `journey ${index + 1}`);

function journeyReport(titles, { status = 'expected', annotations = null, stats = {}, nested = false } = {}) {
  const specs = titles.map(title => ({
    title,
    tests: [{ status, annotations: [], results: [{ status,
      annotations: annotations ?? [{ type: 'dom-sha256', description: digest }] }] }],
  }));
  return {
    stats: { expected: titles.length, unexpected: 0, flaky: 0, skipped: 0, ...stats },
    suites: nested ? [{ title: 'root', specs: [], suites: [{ title: 'nested', specs }] }] : [{ title: 'l07-ui.spec.mjs', specs }],
  };
}

test('the item 13 journey threshold is eleven distinct journeys', () => {
  assert.equal(EXPECTED_JOURNEYS, 11);
  const verdict = validateJourneyReport(journeyReport(journeyTitles), EXPECTED_JOURNEYS);
  assert.equal(verdict.journeys.length, 11);
  assert.deepEqual(verdict.titles, journeyTitles);
  assert.deepEqual(collectJourneys(journeyReport(journeyTitles, { nested: true })), verdict.journeys);
});

test('journey reports below the threshold or with degraded outcomes are refused', () => {
  assert.throws(() => validateJourneyReport(journeyReport(journeyTitles.slice(0, 10)), EXPECTED_JOURNEYS), /JOURNEYS_INCOMPLETE/);
  assert.throws(() => validateJourneyReport(journeyReport(journeyTitles, { stats: { unexpected: 1 } }), EXPECTED_JOURNEYS), /JOURNEYS_UNEXPECTED/);
  assert.throws(() => validateJourneyReport(journeyReport(journeyTitles, { stats: { flaky: 1 } }), EXPECTED_JOURNEYS), /JOURNEYS_UNEXPECTED/);
  assert.throws(() => validateJourneyReport(journeyReport(journeyTitles, { stats: { skipped: 1 } }), EXPECTED_JOURNEYS), /JOURNEYS_SKIPPED/);
});

test('journey evidence needs a DOM digest and a unique title per journey', () => {
  assert.throws(() => validateJourneyReport(journeyReport(journeyTitles, { annotations: [] }), EXPECTED_JOURNEYS), /JOURNEYS_EVIDENCE_INVALID/);
  assert.throws(() => validateJourneyReport(journeyReport(journeyTitles, {
    annotations: [{ type: 'dom-sha256', description: 'not-a-digest' }] }), EXPECTED_JOURNEYS), /JOURNEYS_EVIDENCE_INVALID/);
  assert.throws(() => validateJourneyReport(journeyReport(journeyTitles, { status: 'skipped' }), EXPECTED_JOURNEYS), /JOURNEYS_EVIDENCE_INVALID/);
  const duplicated = [...journeyTitles.slice(0, EXPECTED_JOURNEYS - 1), journeyTitles[0]];
  assert.throws(() => validateJourneyReport(journeyReport(duplicated), EXPECTED_JOURNEYS), /JOURNEYS_EVIDENCE_INVALID/);
});
