import assert from 'node:assert/strict';
import test from 'node:test';

import {
  IMAGE,
  containerName,
  expectedMarkers,
  markerResult,
  parseLsn,
  parseTimestamp,
  recoverySettings,
  validateRestoredMarkers,
  validateWalName,
} from './pitr-validation.mjs';

test('pins the PostgreSQL 16.16 image by digest', () => {
  assert.match(IMAGE, /^postgres@sha256:[0-9a-f]{64}$/);
});

test('accepts only canonical WAL archive names', () => {
  assert.equal(validateWalName('000000010000000000000001'), '000000010000000000000001');
  assert.equal(validateWalName('000000010000000000000001.partial'), '000000010000000000000001.partial');
  assert.equal(validateWalName('00000001.history'), '00000001.history');
  for (const name of [
    '',
    '00000001000000000000000',
    '0000000100000000000000010',
    '00000001000000000000000g',
    '00000001000000000000000a',
    '../000000010000000000000001',
    '000000010000000000000001\n',
    '0000000g.history',
    '00000001.historyx',
  ]) {
    assert.throws(() => validateWalName(name), /PITR_WAL_NAME_INVALID/);
  }
});

test('validates LSN and UTC recovery timestamps', () => {
  assert.equal(parseLsn('0/16B3748'), '0/16B3748');
  assert.equal(parseLsn('1A/0000000'), '1A/0000000');
  for (const lsn of ['', '0', '0/ZZ', '0/123456789', '0/1\n']) {
    assert.throws(() => parseLsn(lsn), /PITR_LSN_INVALID/);
  }
  assert.equal(parseTimestamp('2026-12-24T18:00:00.123Z'), '2026-12-24T18:00:00.123Z');
  for (const time of ['', '2026-12-24 18:00:00', '2026-13-40T99:99:99.000Z', '2026-12-24T18:00:00+02:00']) {
    assert.throws(() => parseTimestamp(time), /PITR_TIME_INVALID/);
  }
});

test('builds exact inclusive recovery settings for one target', () => {
  const lsnSettings = recoverySettings({ targetLsn: '0/16B3748' });
  assert.match(lsnSettings, /^restore_command = 'cp \/var\/lib\/postgresql\/archive\/%f %p'$/m);
  assert.match(lsnSettings, /^recovery_target_action = 'promote'$/m);
  assert.match(lsnSettings, /^recovery_target_inclusive = on$/m);
  assert.match(lsnSettings, /^recovery_target_lsn = '0\/16B3748'$/m);
  assert.doesNotMatch(lsnSettings, /recovery_target_time/);

  const timeSettings = recoverySettings({ targetTime: '2026-12-24T18:00:00.123Z' });
  assert.match(timeSettings, /^recovery_target_time = '2026-12-24 18:00:00\.123\+00'$/m);
  assert.doesNotMatch(timeSettings, /recovery_target_lsn/);

  assert.throws(() => recoverySettings({}), /PITR_TARGET_INVALID/);
  assert.throws(
    () => recoverySettings({ targetLsn: '0/16B3748', targetTime: '2026-12-24T18:00:00.123Z' }),
    /PITR_TARGET_INVALID/,
  );
  assert.throws(() => recoverySettings({ targetLsn: '0/16B3748', archiveDir: "x'; rm -rf /" }), /PITR_ARCHIVE_DIR_INVALID/);
});

test('checks restored marker sets and rejects partial or unexpected markers', () => {
  const expected = expectedMarkers(['A', 'B']);
  assert.equal(expected, 'A,B');
  assert.equal(validateRestoredMarkers('A,B', expected), 'A,B');
  assert.throws(() => validateRestoredMarkers('A,B,C', expected), /PITR_MARKER_MISMATCH/);
  assert.throws(() => validateRestoredMarkers('A', expected), /PITR_MARKER_MISMATCH/);
  assert.equal(markerResult('A,B'), 'A,B');
  assert.equal(markerResult({ note: 'A,B' }), '[object Object]');
  assert.equal(markerResult([{ note: 'A' }, { note: 'B' }]), 'A,B');
  assert.throws(() => expectedMarkers([]), /PITR_MARKER_INVALID/);
  assert.throws(() => expectedMarkers(['A;DROP TABLE x']), /PITR_MARKER_INVALID/);
});

test('uses unique label-safe disposable container names', () => {
  const name = containerName('0123456789ab', 'primary');
  assert.equal(name, 'authority-pro-pitr-primary-0123456789ab');
  assert.ok(name.length <= 63);
  assert.throws(() => containerName('abc', 'primary'), /PITR_CONTAINER_NAME_INVALID/);
  assert.throws(() => containerName('0123456789ab', 'Bad Role'), /PITR_CONTAINER_NAME_INVALID/);
  assert.throws(() => containerName('0123456789ab', 'r'.repeat(40)), /PITR_CONTAINER_NAME_INVALID/);
});
