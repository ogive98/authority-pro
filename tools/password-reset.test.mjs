import assert from 'node:assert/strict';
import test from 'node:test';
import {
  ELIGIBLE_DATABASES, parseArguments, parseOutcome, parseSecretLines, requireActivation, sanitizedEnvironment,
} from './password-reset.mjs';

const secret = 'reset-qualification-secret-1234';
const base = ['--database', 'authority_pro_l07_ui_test', '--account', 'l07-ui-operator'];

test('only a disposable qualification database is eligible', () => {
  assert.deepEqual(ELIGIBLE_DATABASES, ['authority_pro_l07_ui_test']);
  assert.ok(!ELIGIBLE_DATABASES.includes('authority_pro'));
  assert.ok(!ELIGIBLE_DATABASES.includes('authority_pro_l05_identity_test'));
});

test('a complete reset request parses with an explicit activation flag', () => {
  assert.deepEqual(parseArguments([...base, '--execute']),
    { execute: true, database: 'authority_pro_l07_ui_test', account: 'l07-ui-operator' });
  assert.deepEqual(parseArguments(['--account', 'l07-ui-operator', '--database',
    'authority_pro_l07_ui_test', '--execute']),
  { execute: true, database: 'authority_pro_l07_ui_test', account: 'l07-ui-operator' });
});

test('execution requires --execute and every value', () => {
  for (const args of [base, [], ['--execute'], ['--database', 'authority_pro_l07_ui_test', '--execute'],
    ['--database', 'authority_pro_l07_ui_test', '--account', 'l07-ui-operator', '--execute', '--execute'],
    [...base, '--execute', '--force'], [...base, '--execute', '--password', 'leaked']]) {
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
    "operator'; DROP TABLE identity.users; --", 'x'.repeat(129)]) {
    assert.throws(() => parseArguments(['--database', 'authority_pro_l07_ui_test', '--account', account,
      '--execute']), /normalized login/);
  }
});

test('the owner activation gate is independent from --execute', () => {
  assert.equal(requireActivation(false, {}), false);
  assert.throws(() => requireActivation(true, {}), /PASSWORD_RESET_DISABLED/);
  assert.throws(() => requireActivation(true, { AUTHORITY_PRO_PASSWORD_RESET: 'yes' }),
    /PASSWORD_RESET_DISABLED/);
  assert.equal(requireActivation(true, { AUTHORITY_PRO_PASSWORD_RESET: 'execute' }), true);
});

test('the secret arrives as exactly two equal strong stdin lines', () => {
  assert.equal(parseSecretLines(`${secret}\n${secret}\n`), secret);
  assert.equal(parseSecretLines(`${secret}\r\n${secret}\r\n`), secret);
  assert.equal(parseSecretLines(`${secret}\n${secret}`), secret);
  for (const text of ['', '\n', secret, `${secret}\n`, `${secret}\n${secret}\nextra\n`,
    `${secret}\nwrong-confirmation-1234567890\n`, 'short\nshort\n',
    `${secret}\n${secret} with space\n`, `${secret}\x00\n${secret}\x00\n`]) {
    assert.throws(() => parseSecretLines(text), /SECRET_LINES_INVALID|SECRET_STRENGTH_INVALID|PASSWORD_MISMATCH/);
  }
  assert.throws(() => parseSecretLines(`${secret}\nwrong-confirmation-1234567890\n`), /PASSWORD_MISMATCH/);
});

test('only the exact packaged outcome is accepted', () => {
  assert.deepEqual(parseOutcome('PASSWORD_RESET sessions=2 revision=3\n'), { sessions: 2, revision: 3 });
  assert.deepEqual(parseOutcome('PASSWORD_RESET sessions=0 revision=4'), { sessions: 0, revision: 4 });
  for (const text of ['ACCOUNT_DISABLED sessions=0 revision=2', 'PASSWORD_RESET sessions=-1 revision=2',
    'PASSWORD_RESET sessions=0 revision=0', 'PASSWORD_RESET session=0 revision=1', '', 'PASSWORD_RESET_OK']) {
    assert.throws(() => parseOutcome(text), /unexpected packaged output/);
  }
});

test('the packaged child never inherits authority or driver overrides', () => {
  const clean = sanitizedEnvironment({ PATH: 'x', AUTHORITY_PRO_MODE: 'data-local',
    AUTHORITY_PRO_DATABASE: 'authority_pro_l07_ui_test', AUTHORITY_PRO_PASSWORD_RESET: 'execute',
    PGPASSWORD: 'x', SPRING_APPLICATION_JSON: '{}', JAVA_HOME: 'x', NODE_OPTIONS: 'x' });
  assert.deepEqual(clean, { PATH: 'x' });
});
