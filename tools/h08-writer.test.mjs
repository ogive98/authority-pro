import assert from 'node:assert/strict';
import test from 'node:test';
import {
  ACTION_CODE, MAX_ROWS, parseArguments, requireActivation, writerStatement,
} from './h08-writer.mjs';

const database = 'authority_pro_l07_ui_test';
const run = '11111111-2222-3333-4444-555555555555';
const now = new Date('2026-12-11T12:00:00.000Z');

test('write is the only command, with a bounded count and a validated run', () => {
  assert.deepEqual(parseArguments(['write', '--database', database, '--run', run], now),
    { command: 'write', execute: false, count: 300, database, run });
  assert.deepEqual(
    parseArguments(['write', '--database', database, '--run', run, '--count', '25', '--execute'], now),
    { command: 'write', execute: true, count: 25, database, run });
  const generated = parseArguments(['write', '--database', database], now);
  assert.match(generated.run, /^[0-9a-f-]{36}$/);
  assert.equal(generated.count, 300);
});

test('only qualification databases are accepted, never main', () => {
  assert.throws(() => parseArguments(['write', '--database', 'authority_pro'], now), /not an eligible/);
  assert.throws(() => parseArguments(['write', '--database', 'authority_pro_restore_drill'], now),
    /not an eligible/);
  assert.throws(() => parseArguments(['write'], now), /Choose --database/);
  assert.throws(() => parseArguments(['anchor', '--database', database], now), /choose write/);
});

test('count, run and instant refusals are explicit', () => {
  assert.throws(() => parseArguments(['write', '--database', database, '--count', '0'], now), /1\.\.1000/);
  assert.throws(() => parseArguments(['write', '--database', database, '--count', '1001'], now), /1\.\.1000/);
  assert.throws(() => parseArguments(['write', '--database', database, '--count', '12a'], now), /1\.\.1000/);
  assert.throws(() => parseArguments(['write', '--database', database, '--run', 'run-1'], now), /lowercase UUID/);
  assert.throws(() => parseArguments(['write', '--database', database, '--at', '2026-12-11T12:00:00Z'], now),
    /millisecond UTC instant/);
  assert.throws(() => parseArguments(['write', '--database', database, '--at', '2026-12-11T12:00:00.001Z'], now),
    /must not be in the future/);
});

test('the statement writes inert run-owned control-plane rows and nothing else', () => {
  const statement = writerStatement(database, run, 1, 30);
  assert.match(statement, new RegExp(`^INSERT INTO audit\\.control_plane_records`));
  assert.match(statement, new RegExp(`'${ACTION_CODE}'`));
  assert.match(statement, new RegExp(`'h08-${run}-'`));
  assert.match(statement, /generate_series\(1, 30\)/);
  assert.match(statement, /'00000000-0000-0000-0000-000000000000'/);
  assert.doesNotMatch(statement, /UPDATE|DELETE|DROP|TRUNCATE/);
  assert.doesNotMatch(statement, /occurred_at/);
  const backdated = writerStatement(database, run, 1, 1, '2026-12-07T00:00:00.000Z');
  assert.match(backdated, /occurred_at/);
  assert.match(backdated, /'2026-12-07T00:00:00\.000Z'::timestamptz/);
});

test('statement bounds and foreign identifiers are refused before any SQL', () => {
  assert.throws(() => writerStatement('authority_pro', run, 1, 30), /unknown database/);
  assert.throws(() => writerStatement(database, run, 0, 30), /invalid batch bounds/);
  assert.throws(() => writerStatement(database, run, 30, 1), /invalid batch bounds/);
  assert.throws(() => writerStatement(database, run, 1, MAX_ROWS + 1), /invalid batch bounds/);
  assert.throws(() => writerStatement(database, 'x', 1, 1), /invalid run identifier/);
});

test('activation needs the explicit execute flag and environment guard', () => {
  assert.equal(requireActivation(false, {}), false);
  assert.throws(() => requireActivation(true, {}), /H08_WRITER_DISABLED/);
  assert.equal(requireActivation(true, { AUTHORITY_PRO_H08_WRITER: 'execute' }), true);
});
