import { spawnSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import {
  chmodSync,
  cpSync,
  existsSync,
  mkdirSync,
  mkdtempSync,
  readdirSync,
  readFileSync,
  rmSync,
  statSync,
  writeFileSync,
} from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';
import { pathToFileURL } from 'node:url';

export const IMAGE =
  'postgres@sha256:e7642ac3e515e24afb33f63eb6a21f3326e4c0ae6110129f5ef206ee48502c93';
export const LABEL = 'com.authoritypro.pitr-validation';
const CONTAINER_PREFIX = 'authority-pro-pitr-';
const ARCHIVE_DIR = '/var/lib/postgresql/archive';
const BACKUP_DIR = '/var/lib/postgresql/backup';
const WAL_NAME = /^[0-9A-F]{24}(\.partial)?$|^[0-9A-F]{8}\.history$/;
const LSN = /^[0-9A-F]{1,8}\/[0-9A-F]{1,8}$/;
const TIMESTAMP = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/;
const MARKER = /^[A-Za-z0-9_-]{1,32}$/;
const SAFE_NAME = /^[a-z][a-z0-9-]{1,24}$/;

export function validateWalName(name) {
  if (typeof name !== 'string' || !WAL_NAME.test(name)) throw new Error('PITR_WAL_NAME_INVALID');
  return name;
}

export function parseLsn(lsn) {
  if (typeof lsn !== 'string' || !LSN.test(lsn)) throw new Error('PITR_LSN_INVALID');
  return lsn;
}

export function parseTimestamp(timestamp) {
  if (typeof timestamp !== 'string' || !TIMESTAMP.test(timestamp) || Number.isNaN(Date.parse(timestamp))) {
    throw new Error('PITR_TIME_INVALID');
  }
  return timestamp;
}

export function expectedMarkers(markers) {
  if (!Array.isArray(markers) || markers.length === 0 || markers.some(marker => !MARKER.test(marker))) {
    throw new Error('PITR_MARKER_INVALID');
  }
  return markers.join(',');
}

export function validateRestoredMarkers(actual, expected) {
  if (actual !== expected) throw new Error('PITR_MARKER_MISMATCH');
  return actual;
}

export function recoverySettings({ targetLsn = null, targetTime = null, archiveDir = ARCHIVE_DIR }) {
  if (typeof archiveDir !== 'string' || !/^\/[A-Za-z0-9_./-]+$/.test(archiveDir)) {
    throw new Error('PITR_ARCHIVE_DIR_INVALID');
  }
  if ((targetLsn === null) === (targetTime === null)) throw new Error('PITR_TARGET_INVALID');
  const target = targetLsn !== null ? `recovery_target_lsn = '${parseLsn(targetLsn)}'`
    : `recovery_target_time = '${parseTimestamp(targetTime).replace('T', ' ').replace(/Z$/, '+00')}'`;
  return [
    `restore_command = 'cp ${archiveDir}/%f %p'`,
    'recovery_target_action = \'promote\'',
    'recovery_target_inclusive = on',
    target,
    '',
  ].join('\n');
}

export function containerName(runId, role) {
  if (typeof runId !== 'string' || !/^[0-9a-f]{12,16}$/.test(runId) || !SAFE_NAME.test(role)) {
    throw new Error('PITR_CONTAINER_NAME_INVALID');
  }
  const name = `${CONTAINER_PREFIX}${role}-${runId}`;
  if (name.length > 63) throw new Error('PITR_CONTAINER_NAME_INVALID');
  return name;
}

export function markerResult(rows) {
  if (Array.isArray(rows)) return rows.map(row => row?.note).filter(value => typeof value === 'string').join(',');
  return String(rows ?? '');
}

function writableDir(path) {
  mkdirSync(path, { recursive: true });
  if (process.platform !== 'win32') chmodSync(path, 0o777);
  return path;
}

function copyDirectoryContents(source, destination) {
  mkdirSync(destination, { recursive: true });
  for (const entry of readdirSync(source)) {
    cpSync(join(source, entry), join(destination, entry), { recursive: true });
  }
}

function docker(args, { input, timeout = 180000, allowFailure = false } = {}) {
  const result = spawnSync('docker', args, {
    input,
    encoding: 'utf8',
    windowsHide: true,
    timeout,
    maxBuffer: 8 * 1024 * 1024,
  });
  if (result.error) throw new Error('PITR_DOCKER_UNAVAILABLE');
  if (result.status !== 0 && !allowFailure) throw new Error('PITR_DOCKER_COMMAND_FAILED');
  return { status: result.status ?? 1, stdout: result.stdout ?? '', stderr: result.stderr ?? '' };
}

function containerExists(name) {
  return docker(['container', 'inspect', '--format', '{{.Name}}', name], { allowFailure: true }).status === 0;
}

function inspectRunning(name) {
  const result = docker(['container', 'inspect', '--format', '{{json .State.Running}}', name], {
    allowFailure: true,
  });
  return result.status === 0 && result.stdout.trim() === 'true';
}

function psql(name, sql, allowFailure = false) {
  return docker(
    ['exec', name, 'psql', '-X', '-v', 'ON_ERROR_STOP=1', '-At', '-h', '127.0.0.1', '-U', 'postgres',
      '-d', 'postgres', '-c', sql],
    { allowFailure, timeout: 60000 },
  );
}

function queryScalar(name, sql) {
  const result = psql(name, sql, true);
  return result.status === 0 ? result.stdout.trim() : null;
}

async function waitFor(check, timeoutMs, failureCode) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    if (check()) return true;
    await delay(300);
  }
  throw new Error(failureCode);
}

async function waitReady(name, timeoutMs = 240000) {
  await waitFor(() => {
    if (!inspectRunning(name)) throw new Error('PITR_CONTAINER_EXITED');
    const result = docker(['exec', name, 'pg_isready', '-q', '-h', '127.0.0.1', '-U', 'postgres'], {
      allowFailure: true, timeout: 60000,
    });
    return result.status === 0;
  }, timeoutMs, 'PITR_DATABASE_START_TIMEOUT');
}

async function waitPromoted(name, timeoutMs = 180000) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    if (!inspectRunning(name)) throw new Error('PITR_RESTORE_EXITED');
    const value = queryScalar(name, 'SELECT pg_is_in_recovery()');
    if (value === 'f') return;
    await delay(300);
  }
  throw new Error('PITR_RESTORE_PROMOTION_TIMEOUT');
}

async function waitBlocked(name, timeoutMs = 10000) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    if (!inspectRunning(name)) return true;
    const value = queryScalar(name, 'SELECT pg_is_in_recovery()');
    if (value === 'f') return false;
    await delay(300);
  }
  return !inspectRunning(name) || queryScalar(name, 'SELECT pg_is_in_recovery()') !== 'f';
}

function waitArchiveFile(archiveDir, name, timeoutMs = 20000) {
  const path = join(archiveDir, validateWalName(name));
  const deadline = Date.now() + timeoutMs;
  return new Promise((resolvePromise, reject) => {
    const check = () => {
      if (existsSync(path) && statSync(path).size > 0) return resolvePromise(true);
      if (Date.now() >= deadline) return reject(new Error('PITR_WAL_ARCHIVE_TIMEOUT'));
      return setTimeout(check, 250);
    };
    check();
  });
}

function archiveFiles(archiveDir) {
  if (!existsSync(archiveDir)) return [];
  return readdirSync(archiveDir).filter(name => /^[0-9A-F]{24}$/.test(name)).sort();
}

function helperCopy(image, runId, restoreDir, baseDir, configDir) {
  const mounts = [
    '-v', `${join(baseDir, 'base')}:${BACKUP_DIR}/base:ro`,
    '-v', `${restoreDir}:/restore:rw`,
    '-v', `${configDir}:/config:ro`,
  ];
  const script = [
    'set -eu',
    'cp -a /var/lib/postgresql/backup/base/. /restore/',
    'cp /config/postgresql.auto.conf /restore/postgresql.auto.conf',
    'cp /config/recovery.signal /restore/recovery.signal',
    'chown postgres:postgres /restore',
    'chown -R postgres:postgres /restore',
    'chmod 0700 /restore',
    'chmod -R go-rwx /restore',
    'test -s /restore/PG_VERSION',
  ].join(' && ');
  docker(
    ['run', '--rm', '--network', 'none', '--label', `${LABEL}=${runId}`, ...mounts, '--entrypoint', 'sh',
      image, '-c', script],
    { timeout: 180000 },
  );
}

function startRestore(image, runId, name, restoreDir, archiveDir) {
  if (containerExists(name)) throw new Error('PITR_CONTAINER_COLLISION');
  docker([
    'run', '-d',
    '--name', name,
    '--label', `${LABEL}=${runId}`,
    '--network', 'none',
    '--memory', '256m',
    '--memory-swap', '256m',
    '--cpus', '0.5',
    '--pids-limit', '128',
    '-e', 'POSTGRES_HOST_AUTH_METHOD=trust',
    '-v', `${restoreDir}:/var/lib/postgresql/data:rw`,
    '-v', `${archiveDir}:${ARCHIVE_DIR}:ro`,
    image,
  ]);
}

function restoreConfigDir(root, target) {
  const dir = writableDir(join(root, 'configs', target.name));
  writeFileSync(join(dir, 'postgresql.auto.conf'), target.settings, { mode: 0o644 });
  writeFileSync(join(dir, 'recovery.signal'), '', { mode: 0o644 });
  return dir;
}

function safeTargetName(name) {
  return name.replace(/[^a-zA-Z0-9-]/g, '-');
}

export async function executePitrValidation(options = {}) {
  const image = options.image ?? IMAGE;
  const memory = options.minimumMemory ?? 0;
  if (memory && Number.isFinite(options.freeMemory) && options.freeMemory < memory) {
    throw new Error('PITR_MEMORY_GUARD_REFUSED');
  }
  docker(['info', '--format', '{{.ServerVersion}}'], { timeout: 30000 });
  const runId = randomBytes(8).toString('hex');
  const label = `pitr-validation-${runId}`;
  const root = mkdtempSync(join(tmpdir(), 'authority-pro-pitr-'));
  const created = [];
  const cleanup = () => {
    for (const name of created) {
      try {
        docker(['rm', '-f', name], { allowFailure: true, timeout: 30000 });
      } catch {
        // best-effort cleanup must never hide the validation result
      }
    }
    try {
      docker(['run', '--rm', '--network', 'none', '--entrypoint', 'sh',
        '-v', `${root}:/work:rw`, image, '-c', 'rm -rf /work/*'], { allowFailure: true, timeout: 30000 });
    } catch {
      // best-effort cleanup must never hide the validation result
    }
    try {
      rmSync(root, { recursive: true, force: true });
    } catch {
      // best-effort cleanup must never hide the validation result
    }
  };
  try {
    const pgdata = writableDir(join(root, 'pgdata'));
    const archiveDir = writableDir(join(root, 'archive'));
    const backupDir = writableDir(join(root, 'backup'));
    const primary = containerName(runId, 'primary');
    if (containerExists(primary)) throw new Error('PITR_CONTAINER_COLLISION');
    docker([
      'run', '-d',
      '--name', primary,
      '--label', `${LABEL}=${runId}`,
      '--network', 'none',
      '--memory', '256m',
      '--memory-swap', '256m',
      '--cpus', '0.5',
      '--pids-limit', '128',
      '-e', 'POSTGRES_HOST_AUTH_METHOD=trust',
      '-v', `${pgdata}:/var/lib/postgresql/data:rw`,
      '-v', `${archiveDir}:${ARCHIVE_DIR}:rw`,
      '-v', `${backupDir}:${BACKUP_DIR}:rw`,
      image,
      '-c', 'wal_level=replica',
      '-c', 'archive_mode=on',
      '-c', 'archive_timeout=1s',
      '-c', `archive_command=test ! -f ${ARCHIVE_DIR}/%f && install -m 0644 %p ${ARCHIVE_DIR}/%f`,
      '-c', 'max_wal_senders=3',
      '-c', 'fsync=on',
      '-c', 'synchronous_commit=on',
    ]);
    created.push(primary);
    await waitReady(primary);

    psql(primary,
      'CREATE TABLE pitr_marker (sequence integer PRIMARY KEY, note text NOT NULL); '
      + "INSERT INTO pitr_marker VALUES (1, 'A'); SELECT pg_switch_wal();");
    await waitFor(() => archiveFiles(archiveDir).length >= 1, 20000, 'PITR_INITIAL_WAL_NOT_ARCHIVED');

    docker(['exec', primary, 'pg_basebackup', '-h', '127.0.0.1', '-U', 'postgres',
      '-D', `${BACKUP_DIR}/base`, '-Fp', '-X', 'stream', '--checkpoint=fast',
      '--manifest-checksums=SHA256', '--no-password', '--progress'], { timeout: 180000 });
    const baseCheck = docker(['exec', primary, 'test', '-f', `${BACKUP_DIR}/base/PG_VERSION`], {
      allowFailure: true, timeout: 15000,
    });
    const manifestCheck = docker(['exec', primary, 'test', '-f', `${BACKUP_DIR}/base/backup_manifest`], {
      allowFailure: true, timeout: 15000,
    });
    if (baseCheck.status !== 0 || manifestCheck.status !== 0) throw new Error('PITR_BASE_BACKUP_INVALID');

    psql(primary, 'SELECT pg_switch_wal();');
    psql(primary, "INSERT INTO pitr_marker VALUES (2, 'B');");
    const lsnAfterB = queryScalar(primary, 'SELECT pg_current_wal_lsn()');
    parseLsn(lsnAfterB);
    const bSegment = queryScalar(primary, `SELECT pg_walfile_name('${lsnAfterB}')`);
    validateWalName(bSegment);
    psql(primary, 'SELECT pg_switch_wal();');
    await waitArchiveFile(archiveDir, bSegment);

    await delay(1200);
    const targetTime = queryScalar(primary,
      `SELECT to_char(clock_timestamp() AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.MS"Z"')`);
    parseTimestamp(targetTime);
    await delay(1200);

    psql(primary, "INSERT INTO pitr_marker VALUES (3, 'C');");
    const cSegment = queryScalar(primary, 'SELECT pg_walfile_name(pg_current_wal_lsn())');
    validateWalName(cSegment);
    psql(primary, 'SELECT pg_switch_wal();');
    await waitArchiveFile(archiveDir, cSegment);
    await delay(500);

    const archived = archiveFiles(archiveDir);
    if (archived.length < 3 || !archived.includes(bSegment) || !archived.includes(cSegment)) {
      throw new Error('PITR_WAL_ARCHIVE_INCOMPLETE');
    }

    docker(['stop', '-t', '15', primary], { timeout: 30000 });

    const expected = expectedMarkers(['A', 'B']);
    const checks = {
      archiveFiles: archived.length,
      baseBackupManifest: true,
      lsnRestore: null,
      timeRestore: null,
      missingWalBlockedPromotion: false,
      corruptWalBlockedPromotion: false,
    };
    const targets = { lsn: lsnAfterB, time: targetTime };

    const verifyRestore = async (suffix, settings, archiveSource) => {
      const name = containerName(runId, suffix);
      const restoreDir = join(root, `restore-${suffix}`);
      mkdirSync(restoreDir, { recursive: false });
      const configDir = restoreConfigDir(root, { name: safeTargetName(suffix), settings });
      helperCopy(image, runId, restoreDir, backupDir, configDir);
      startRestore(image, runId, name, restoreDir, archiveSource);
      created.push(name);
      await waitPromoted(name);
      const result = queryScalar(name, "SELECT string_agg(note, ',' ORDER BY sequence) FROM pitr_marker");
      validateRestoredMarkers(markerResult(result), expected);
      docker(['stop', '-t', '10', name], { timeout: 30000 });
      return { name, result };
    };

    const lsn = await verifyRestore(
      'lsn',
      recoverySettings({ targetLsn: lsnAfterB }),
      archiveDir,
    );
    checks.lsnRestore = { passed: true, markers: lsn.result };

    const time = await verifyRestore(
      'time',
      recoverySettings({ targetTime }),
      archiveDir,
    );
    checks.timeRestore = { passed: true, markers: time.result };

    const archiveGapDir = join(root, 'archive-gap');
    copyDirectoryContents(archiveDir, archiveGapDir);
    rmSync(join(archiveGapDir, bSegment), { force: true });
    const gapName = containerName(runId, 'gap');
    const gapDir = join(root, 'restore-gap');
    mkdirSync(gapDir, { recursive: false });
    const gapConfig = restoreConfigDir(root, {
      name: safeTargetName('gap'),
      settings: recoverySettings({ targetLsn: lsnAfterB }),
    });
    helperCopy(image, runId, gapDir, backupDir, gapConfig);
    startRestore(image, runId, gapName, gapDir, archiveGapDir);
    created.push(gapName);
    checks.missingWalBlockedPromotion = await waitBlocked(gapName, 10000);
    docker(['stop', '-t', '10', gapName], { allowFailure: true, timeout: 30000 });
    if (!checks.missingWalBlockedPromotion) throw new Error('PITR_GAP_PROMOTED');

    const archiveCorruptDir = join(root, 'archive-corrupt');
    copyDirectoryContents(archiveDir, archiveCorruptDir);
    writeFileSync(join(archiveCorruptDir, bSegment), 'not-a-valid-wal-segment\n', { mode: 0o644 });
    const corruptName = containerName(runId, 'corrupt');
    const corruptDir = join(root, 'restore-corrupt');
    mkdirSync(corruptDir, { recursive: false });
    const corruptConfig = restoreConfigDir(root, {
      name: safeTargetName('corrupt'),
      settings: recoverySettings({ targetLsn: lsnAfterB }),
    });
    helperCopy(image, runId, corruptDir, backupDir, corruptConfig);
    startRestore(image, runId, corruptName, corruptDir, archiveCorruptDir);
    created.push(corruptName);
    checks.corruptWalBlockedPromotion = await waitBlocked(corruptName, 10000);
    docker(['stop', '-t', '10', corruptName], { allowFailure: true, timeout: 30000 });
    if (!checks.corruptWalBlockedPromotion) throw new Error('PITR_CORRUPT_PROMOTED');

    return {
      ok: true,
      tool: 'pitr-validation',
      image,
      marker: label,
      checks,
      targets,
    };
  } finally {
    cleanup();
  }
}

const invokedDirectly = process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href;

if (invokedDirectly) {
  try {
    const report = await executePitrValidation();
    console.log(`PITR_VALIDATION_OK ${JSON.stringify(report)}`);
  } catch (error) {
    const code = /^PITR_[A-Z0-9_]+$/.test(error?.message ?? '') ? error.message : 'PITR_VALIDATION_FAILED';
    console.error(`PITR_VALIDATION_FAILED code=${code}`);
    process.exitCode = 1;
  }
}
