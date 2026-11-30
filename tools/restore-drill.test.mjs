import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import test from 'node:test';

import {
  TARGET, SOURCE, dumpHeaderValid, fingerprintDigest, migrationDigests, validateCommand, validateNames,
} from './restore-drill.mjs';

const digest = value => createHash('sha256').update(value).digest('hex');

test('accepts exactly the documented execute command', () => {
  assert.equal(validateCommand(['execute']), 'execute');
  for (const args of [[], ['execute', 'extra'], ['plan'], ['EXECUTE'], [' execute']]) {
    assert.throws(() => validateCommand(args));
  }
});

test('refuses any source or target other than the fixed drill pair', () => {
  assert.deepEqual(validateNames(SOURCE, TARGET), { source: SOURCE, target: TARGET });
  for (const pair of [['postgres', TARGET], [SOURCE, 'authority_pro'], [TARGET, SOURCE],
    ['authority_pro_l03_app_restore', TARGET], [SOURCE, 'authority_pro_restore_drill2']]) {
    assert.throws(() => validateNames(...pair));
  }
});

test('accepts only a bounded PostgreSQL custom archive', () => {
  const good = Buffer.concat([Buffer.from('PGDMP'), Buffer.alloc(10)]);
  assert.equal(dumpHeaderValid(good), true);
  assert.equal(dumpHeaderValid(Buffer.from('PGDMP')), false);
  assert.equal(dumpHeaderValid(Buffer.from('PGDMX' + 'x'.repeat(10))), false);
  assert.equal(dumpHeaderValid(Buffer.alloc(65 * 1024 * 1024, 1)), false);
  assert.equal(dumpHeaderValid('PGDMP00000'), false);
});

test('digests exactly the five forward-only migrations', () => {
  const entries = ['V1__tenancy_foundation.sql', 'V2__audit_foundation.sql',
    'V3__identity_access_foundation.sql', 'V4__session_store_and_provisioning.sql',
    'V5__platform_inventory_permission.sql'].map(name => ({ name, content: `-- ${name}` }));
  const digests = migrationDigests(entries);
  assert.deepEqual(Object.keys(digests).sort(), ['V1', 'V2', 'V3', 'V4', 'V5']);
  assert.equal(digests.V1.sha256, digest('-- V1__tenancy_foundation.sql'));
  assert.equal(digests.V5.file, 'V5__platform_inventory_permission.sql');
});

test('refuses missing, duplicated or unexpected migration files', () => {
  const base = ['V1__tenancy_foundation.sql', 'V2__audit_foundation.sql',
    'V3__identity_access_foundation.sql', 'V4__session_store_and_provisioning.sql',
    'V5__platform_inventory_permission.sql'].map(name => ({ name, content: name }));
  assert.throws(() => migrationDigests(base.slice(0, 4)));
  assert.throws(() => migrationDigests([...base.slice(0, 4), { name: 'V4__other.sql', content: 'x' }]));
  assert.throws(() => migrationDigests([...base.slice(0, 4), { name: 'R1__repeat.sql', content: 'x' }]));
});

test('fingerprint digests ignore nothing and change with any row', () => {
  const rows = ['policy|tenancy.tenants.isolation|ALL|true|true|{public}', 'relation|tenancy.tenants|r|owner|true|'];
  assert.equal(fingerprintDigest(rows), digest(rows.join('\n')));
  assert.notEqual(fingerprintDigest(rows), fingerprintDigest([...rows, 'rowcount|tenancy.tenants|1']));
  assert.equal(fingerprintDigest([...rows].reverse()), digest([...rows].reverse().join('\n')));
  assert.throws(() => fingerprintDigest('relation|x'));
});
