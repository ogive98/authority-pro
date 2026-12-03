import assert from 'node:assert/strict';
import test from 'node:test';
import {
  ELIGIBLE_DATABASES, parseArguments, parseOutcome, requireActivation, sanitizedEnvironment,
} from './operator-sessions.mjs';

const base = ['--database', 'authority_pro_l07_ui_test', '--account', 'l07-ui-operator'];

test('only a disposable qualification database is eligible', () => {
  assert.deepEqual(ELIGIBLE_DATABASES, ['authority_pro_l07_ui_test']);
  assert.ok(!ELIGIBLE_DATABASES.includes('authority_pro'));
  assert.ok(!ELIGIBLE_DATABASES.includes('authority_pro_l05_identity_test'));
});

test('a complete revocation request parses with an explicit activation flag', () => {
  assert.deepEqual(parseArguments([...base, '--execute']),
    { execute: true, database: 'authority_pro_l07_ui_test', account: 'l07-ui-operator' });
  assert.deepEqual(parseArguments(['--account', 'l07-ui-operator', '--database',
    'authority_pro_l07_ui_test', '--execute']),
  { execute: true, database: 'authority_pro_l07_ui_test', account: 'l07-ui-operator' });
});

test('execution requires --execute and every value exactly once', () => {
  for (const args of [base, [], ['--execute'], ['--database', 'authority_pro_l07_ui_test', '--execute'],
    ['--database', 'authority_pro_l07_ui_test', '--account', 'l07-ui-operator', '--execute', '--execute'],
    [...base, '--execute', '--force'], [...base, '--execute', '--password', 'leaked'],
    ['--database', 'authority_pro_l07_ui_test', '--database', 'authority_pro_l07_ui_test',
      '--account', 'l07-ui-operator', '--execute']]) {
    assert.throws(() => parseArguments(args),
      /--execute is required|requires a value|given once|eligible qualification database|normalized login|Unexpected/);
  }
});

test('database and login are closed sets', () => {
  for (const database of ['authority_pro', 'postgres', '', 'authority_pro_l05_identity_test',
    'authority_pro_l07_ui_test2', 'Authority_pro_l07_ui_test']) {
    assert.throws(() => parseArguments(['--database', database, '--account', 'l07-ui-operator', '--execute']),
      /eligible qualification database/);
  }
  for (const account of ['', 'ab', 'Operator.Target', 'operator target',
    "operator'; DELETE FROM identity.spring_session; --", 'x'.repeat(129)]) {
    assert.throws(() => parseArguments(['--database', 'authority_pro_l07_ui_test', '--account', account,
      '--execute']), /normalized login/);
  }
});

test('the owner activation gate is independent from --execute', () => {
  assert.equal(requireActivation(false, {}), false);
  assert.throws(() => requireActivation(true, {}), /SESSIONS_REVOKE_DISABLED/);
  assert.throws(() => requireActivation(true, { AUTHORITY_PRO_SESSIONS_REVOKE: 'yes' }),
    /SESSIONS_REVOKE_DISABLED/);
  assert.equal(requireActivation(true, { AUTHORITY_PRO_SESSIONS_REVOKE: 'execute' }), true);
});

test('only the exact packaged outcome is accepted', () => {
  assert.deepEqual(parseOutcome('SESSIONS_REVOKED sessions=2\n'), { sessions: 2 });
  assert.deepEqual(parseOutcome('SESSIONS_REVOKED sessions=0'), { sessions: 0 });
  for (const text of ['ACCOUNT_DISABLED sessions=0 revision=2', 'SESSIONS_REVOKED sessions=-1',
    'SESSIONS_REVOKED session=1', 'SESSIONS_REVOKED sessions=01', '', 'SESSIONS_REVOKE_OK']) {
    assert.throws(() => parseOutcome(text), /unexpected packaged output/);
  }
});

test('the packaged child never inherits authority or driver overrides', () => {
  const clean = sanitizedEnvironment({ PATH: 'x', AUTHORITY_PRO_MODE: 'revoke-sessions-local',
    AUTHORITY_PRO_DATABASE: 'authority_pro_l07_ui_test', AUTHORITY_PRO_SESSIONS_REVOKE: 'execute',
    PGPASSWORD: 'x', SPRING_APPLICATION_JSON: '{}', JAVA_HOME: 'x', NODE_OPTIONS: 'x' });
  assert.deepEqual(clean, { PATH: 'x' });
});
