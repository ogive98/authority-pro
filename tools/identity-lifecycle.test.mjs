import assert from 'node:assert/strict';
import test from 'node:test';
import {
  ACTIONS, ELIGIBLE_DATABASES, parseArguments, parseOutcome, requireActivation, sanitizedEnvironment,
} from './identity-lifecycle.mjs';

const base = ['--database', 'authority_pro_l07_ui_test', '--account', 'operator.target', '--action', 'disable'];

test('only a disposable qualification database is eligible', () => {
  assert.deepEqual(ELIGIBLE_DATABASES, ['authority_pro_l07_ui_test']);
  assert.ok(!ELIGIBLE_DATABASES.includes('authority_pro'));
  assert.ok(!ELIGIBLE_DATABASES.includes('authority_pro_l05_identity_test'));
});

test('a complete disable or enable request parses with an explicit activation flag', () => {
  assert.deepEqual(parseArguments([...base, '--execute']),
    { execute: true, database: 'authority_pro_l07_ui_test', account: 'operator.target', action: 'disable' });
  assert.deepEqual(parseArguments(['--action', 'enable', '--account', 'l07-ui-operator',
    '--database', 'authority_pro_l07_ui_test', '--execute']),
  { execute: true, database: 'authority_pro_l07_ui_test', account: 'l07-ui-operator', action: 'enable' });
  assert.deepEqual(ACTIONS, ['disable', 'enable']);
});

test('execution requires --execute and every value', () => {
  for (const args of [base, [], ['--execute'], ['--database', 'authority_pro_l07_ui_test', '--execute'],
    ['--database', 'authority_pro_l07_ui_test', '--account', 'operator.target'],
    ['--database', 'authority_pro_l07_ui_test', '--action', 'disable'],
    ['--database', 'authority_pro_l07_ui_test', '--account', 'operator.target', '--action', 'disable', '--execute',
      '--execute']]) {
    assert.throws(() => parseArguments(args),
      /--execute is required|requires a value|given once|eligible qualification database|normalized login|--action must be/);
  }
});

test('database, login and action are closed sets', () => {
  for (const database of ['authority_pro', 'postgres', '', 'authority_pro_l05_identity_test',
    'authority_pro_l07_ui_test2', 'Authority_pro_l07_ui_test']) {
    assert.throws(() => parseArguments(['--database', database, '--account', 'operator.target',
      '--action', 'disable', '--execute']), /eligible qualification database/);
  }
  for (const account of ['', 'ab', 'Operator.Target', 'operator target', "operator'; DROP TABLE identity.users; --",
    'x'.repeat(129)]) {
    assert.throws(() => parseArguments(['--database', 'authority_pro_l07_ui_test', '--account', account,
      '--action', 'disable', '--execute']), /normalized login/);
  }
  for (const action of ['delete', 'disable ', 'DISABLE', '']) {
    assert.throws(() => parseArguments(['--database', 'authority_pro_l07_ui_test', '--account', 'operator.target',
      '--action', action, '--execute']), /--action must be disable or enable/);
  }
  assert.throws(() => parseArguments([...base, '--execute', '--force']), /Unexpected lifecycle argument/);
});

test('the owner activation gate is independent from --execute', () => {
  assert.equal(requireActivation(false, {}), false);
  assert.throws(() => requireActivation(true, {}), /IDENTITY_LIFECYCLE_DISABLED/);
  assert.throws(() => requireActivation(true, { AUTHORITY_PRO_IDENTITY_LIFECYCLE: 'yes' }),
    /IDENTITY_LIFECYCLE_DISABLED/);
  assert.equal(requireActivation(true, { AUTHORITY_PRO_IDENTITY_LIFECYCLE: 'execute' }), true);
});

test('only the exact packaged outcome is accepted for the requested action', () => {
  assert.deepEqual(parseOutcome('ACCOUNT_DISABLED sessions=2 revision=3\n', 'disable'),
    { status: 'disabled', sessions: 2, revision: 3 });
  assert.deepEqual(parseOutcome('ACCOUNT_ENABLED sessions=0 revision=4', 'enable'),
    { status: 'active', sessions: 0, revision: 4 });
  for (const [text, action] of [['ACCOUNT_ENABLED sessions=0 revision=2', 'disable'],
    ['ACCOUNT_DISABLED sessions=0 revision=2', 'enable'],
    ['ACCOUNT_DISABLED sessions=-1 revision=2', 'disable'],
    ['ACCOUNT_DISABLED sessions=0 revision=0', 'disable'],
    ['IDENTITY_LIFECYCLE_OK', 'disable'], ['', 'disable']]) {
    assert.throws(() => parseOutcome(text, action), /unexpected packaged output/);
  }
  assert.throws(() => parseOutcome('ACCOUNT_DISABLED sessions=0 revision=2', 'destroy'), /Only disable or enable/);
});

test('the packaged child never inherits authority or driver overrides', () => {
  const clean = sanitizedEnvironment({ PATH: 'x', AUTHORITY_PRO_MODE: 'data-local',
    AUTHORITY_PRO_DATABASE: 'authority_pro_l07_ui_test', PGPASSWORD: 'x', SPRING_APPLICATION_JSON: '{}',
    JAVA_HOME: 'x', NODE_OPTIONS: 'x' });
  assert.deepEqual(clean, { PATH: 'x' });
});
