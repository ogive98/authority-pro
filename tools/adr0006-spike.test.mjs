import assert from 'node:assert/strict';
import { test } from 'node:test';
import {
  classifyTarget, guardMemory, parseQualificationOutput, redactSecrets, validateDatabaseName, validateEvidence,
} from './adr0006-spike.mjs';

const versions = {
  postgresql: '16.16', 'spring-boot': '4.1.4', 'spring-modulith-events': '2.1.3',
  'spring-jdbc': '7.0.12', flyway: '11.14.1', java: '21.0.13+9-LTS',
};

function lines(verdictOption1 = 'PASS', verdictOption2 = 'PASS') {
  const rows = [];
  for (const [option, verdict] of [[1, verdictOption1], [2, verdictOption2]]) {
    for (let row = 1; row <= 12; row += 1) {
      rows.push(`SPIKE_EVIDENCE option=${option} row=${row} verdict=${verdict} detail=observed row ${row}`);
    }
  }
  const versionLines = Object.entries(versions).map(([key, value]) => `SPIKE_VERSION key=${key} value=${value}`);
  return [...versionLines, ...rows].join('\n');
}

test('validateDatabaseName accepts only the disposable spike database', () => {
  assert.equal(validateDatabaseName('authority_pro_ld_spike'), 'authority_pro_ld_spike');
  for (const name of ['authority_pro', 'postgres', 'authority_pro_l07_ui_test', '', null, undefined]) {
    assert.throws(() => validateDatabaseName(name), /DATABASE_SELECTION_INVALID/);
  }
});

test('classifyTarget only treats an owned marked spike database as disposable', () => {
  assert.equal(classifyTarget([]), 'absent');
  assert.equal(classifyTarget([{ db_owner: 'authority_pro_owner', marker: 'ld-spike-0f0f0f0f-1111-4222-8333-444444444444' }]), 'disposable');
  assert.throws(() => classifyTarget([{ db_owner: 'authority_pro_owner', marker: 'l07-ui-0f0f0f0f-1111-4222-8333-444444444444' }]), /DATABASE_MARKER_INVALID/);
  assert.throws(() => classifyTarget([{ db_owner: 'authority_pro_operator', marker: 'ld-spike-0f0f0f0f-1111-4222-8333-444444444444' }]), /DATABASE_MARKER_INVALID/);
  assert.throws(() => classifyTarget([{ db_owner: 'authority_pro_owner', marker: null }]), /DATABASE_MARKER_INVALID/);
  assert.throws(() => classifyTarget([
    { db_owner: 'authority_pro_owner', marker: 'ld-spike-0f0f0f0f-1111-4222-8333-444444444444' },
    { db_owner: 'authority_pro_owner', marker: 'ld-spike-0f0f0f0f-1111-4222-8333-444444444444' },
  ]), /DATABASE_MARKER_INVALID/);
});

test('guardMemory enforces the 640 MiB floor', () => {
  assert.equal(guardMemory(640 * 1024 * 1024), 640 * 1024 * 1024);
  assert.throws(() => guardMemory(639 * 1024 * 1024), /MEMORY_GUARD_REFUSED/);
  assert.throws(() => guardMemory(Number.NaN), /MEMORY_GUARD_REFUSED/);
});

test('parseQualificationOutput captures versions and every evidence line', () => {
  const parsed = parseQualificationOutput(lines('FAIL', 'PASS'));
  assert.deepEqual(parsed.versions, versions);
  assert.equal(parsed.rows.length, 24);
  assert.deepEqual(parsed.rows[0], { option: 1, row: 1, verdict: 'FAIL', detail: 'observed row 1' });
  assert.deepEqual(parsed.rows[23], { option: 2, row: 12, verdict: 'PASS', detail: 'observed row 12' });
});

test('validateEvidence accepts a complete 12-row matrix per option', () => {
  const validated = validateEvidence(parseQualificationOutput(lines('FAIL', 'PASS')));
  assert.equal(validated.matrix[1].length, 12);
  assert.equal(validated.matrix[1][0].verdict, 'FAIL');
  assert.equal(validated.matrix[2][11].verdict, 'PASS');
  assert.deepEqual(validated.versions, versions);
});

test('validateEvidence refuses missing, duplicate, malformed rows or unexpected versions', () => {
  assert.throws(() => validateEvidence(null), /SPIKE_EVIDENCE_MISSING/);
  const complete = parseQualificationOutput(lines());
  assert.throws(() => validateEvidence({ ...complete, rows: complete.rows.slice(0, 23) }), /SPIKE_EVIDENCE_INCOMPLETE missing rows 2:12/);
  assert.throws(() => validateEvidence({ ...complete, rows: [...complete.rows, complete.rows[0]] }), /SPIKE_EVIDENCE_INVALID duplicate row 1:1/);
  assert.throws(() => validateEvidence({ ...complete, rows: [{ option: 3, row: 1, verdict: 'PASS', detail: 'x' }, ...complete.rows.slice(1)] }), /SPIKE_EVIDENCE_INVALID/);
  assert.throws(() => validateEvidence({ ...complete, rows: [{ option: 1, row: 1, verdict: 'OK', detail: 'x' }, ...complete.rows.slice(1)] }), /SPIKE_EVIDENCE_INVALID/);
  assert.throws(() => validateEvidence({ ...complete, rows: [{ option: 1, row: 1, verdict: 'PASS', detail: ' ' }, ...complete.rows.slice(1)] }), /SPIKE_EVIDENCE_INVALID/);
  assert.throws(() => validateEvidence({ ...complete, versions: { ...versions, postgresql: '17.0' } }), /SPIKE_VERSION_UNEXPECTED/);
  assert.throws(() => validateEvidence({ ...complete, versions: { ...versions, flyway: '' } }), /SPIKE_VERSION_MISSING/);
});

test('redactSecrets masks credential-shaped tokens', () => {
  assert.equal(redactSecrets('value abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG next'), 'value <redacted> next');
  assert.equal(redactSecrets('authority_pro_runtime status'), 'authority_pro_runtime status');
});
