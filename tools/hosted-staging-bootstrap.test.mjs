import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import {
  chmodSync,
  existsSync,
  mkdirSync,
  mkdtempSync,
  readFileSync,
  rmSync,
  writeFileSync,
} from 'node:fs';
import { tmpdir } from 'node:os';
import { delimiter, dirname, join } from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const script = join(root, 'deploy', 'staging', 'bootstrap-authority-pro-staging.sh.example');
const SECRETS = {
  runtime: "rt'pass\\value-001",
  migrator: "mg'pass\\value-002",
  provisioner: "pv'pass\\value-003",
  backup: "bk'pass\\value-004",
};

function posixPath(path) {
  if (process.platform !== 'win32' || !/^[A-Za-z]:[\\/]/.test(path)) return path;
  const normalized = path.replaceAll('\\', '/');
  return `/${normalized[0].toLowerCase()}${normalized.slice(2)}`;
}

function writeExecutable(path, content) {
  writeFileSync(path, content, 'utf8');
  chmodSync(path, 0o755);
}

function workspace(t) {
  const directory = mkdtempSync(join(tmpdir(), 'authority-pro-hosted-staging-'));
  t.after(() => rmSync(directory, { recursive: true, force: true }));
  const bin = join(directory, 'bin');
  mkdirSync(bin);
  const psqlLog = join(directory, 'psql.log');
  const javaLog = join(directory, 'java.log');
  writeExecutable(join(bin, 'id'), '#!/bin/sh\necho "${FAKE_UID:-0}"\n');
  writeExecutable(join(bin, 'runuser'), [
    '#!/bin/sh',
    '[ "$1" = "-u" ] && [ "$2" = "postgres" ] && [ "$3" = "--" ] || exit 97',
    'shift 3',
    'exec "$@"',
    '',
  ].join('\n'));
  writeExecutable(join(bin, 'psql'), [
    '#!/bin/sh',
    'LOG="${FAKE_LOG:?}"',
    '{',
    '  printf "ARGS:"',
    '  for arg in "$@"; do printf " %s" "$arg"; done',
    '  printf "\\n"',
    '  printf "PGPASSWORD=%s\\n" "${PGPASSWORD:+set}"',
    '} >> "$LOG"',
    'INPUT=$(cat)',
    'case "$INPUT" in',
    '  *"CREATE DATABASE authority_pro_staging"*) printf "CREATE_DB\\n" >> "$LOG" ;;',
    'esac',
    'case "$INPUT" in',
    '  *"ALTER ROLE authority_pro_migrator PASSWORD"*)',
    '    printf "ROLE_PASSWORD_MUTATION\\n" >> "$LOG"',
    '    if printf "%s" "$INPUT" | grep -Fq "\x27\x27"; then',
    '      printf "SQL_ESCAPED_QUOTE=yes\\n" >> "$LOG"',
    '    else',
    '      printf "SQL_ESCAPED_QUOTE=no\\n" >> "$LOG"',
    '    fi',
    '    ;;',
    'esac',
    'case "$INPUT" in',
    '  *"password_encryption"*) printf "t\\n" ;;',
    '  *"FROM public.flyway_schema_history"*)',
    '    if [ "${FAKE_HISTORY:-ok}" = invalid ]; then',
    '      printf "1|false|SQL|true\\n"',
    '    else',
    '      i=1',
    '      while [ "$i" -le 14 ]; do printf "%s|true|SQL|true\\n" "$i"; i=$((i + 1)); done',
    '    fi',
    '    ;;',
    '  *"bool_and(parent.rolname = \'authority_pro_owner\'"*) printf "t\\n" ;;',
    '  *"FROM pg_catalog.pg_database WHERE datname = \'authority_pro_staging\'"*)',
    '    if [ "${FAKE_RUN_MODE:-prepare}" = verify ]; then',
    '      if [ "${FAKE_TARGET_MODE:-absent}" = wrong-marker ]; then',
    '        printf "authority_pro_staging|authority_pro_owner|wrong-marker|true|8\\n"',
    '      elif [ "${FAKE_TARGET_MODE:-absent}" = absent ]; then',
    '        :',
    '      else',
    '        printf "authority_pro_staging|authority_pro_owner|authority-pro-staging-hosted|true|8\\n"',
    '      fi',
    '    elif [ "${FAKE_TARGET_MODE:-absent}" = present ] || [ -f "$LOG.target-seen" ]; then',
    '      printf "authority_pro_staging|authority_pro_owner|authority-pro-staging-hosted|true|8\\n"',
    '    else',
    '      : > "$LOG.target-seen"',
    '    fi',
    '    ;;',
    'esac',
    'exit 0',
    '',
  ].join('\n'));
  const migrationCountFile = join(directory, 'migration.count');
  const java = join(directory, 'fake-java');
  writeExecutable(java, [
    '#!/bin/sh',
    `LOG='${posixPath(javaLog)}'`,
    `COUNT_FILE='${posixPath(migrationCountFile)}'`,
    '{',
    '  printf "ARGS:"',
    '  for arg in "$@"; do printf " %s" "$arg"; done',
    '  printf "\\n"',
    '  printf "MODE=%s\\nHOST=%s\\nPORT=%s\\n" "${AUTHORITY_PRO_MODE:-}" "${AUTHORITY_PRO_DB_HOST:-}" "${AUTHORITY_PRO_DB_PORT:-}"',
    '  printf "ENV_KEYS="',
    '  env | awk -F= \'{print $1}\' | sort | tr "\\n" ","',
    '  printf "\\n"',
    '} >> "$LOG"',
    'IFS= read -r PASSWORD_LINE || [ -n "$PASSWORD_LINE" ]',
    '[ -n "$PASSWORD_LINE" ] || exit 2',
    'EXTRA=$(cat)',
    '[ -z "$EXTRA" ] || exit 2',
    'case "$AUTHORITY_PRO_MODE" in',
    '  migrate-staging-local)',
    '    if [ -f "$COUNT_FILE" ]; then IFS= read -r MIGRATION_COUNT < "$COUNT_FILE"; else MIGRATION_COUNT=14; fi',
    '    printf "MIGRATION_OK count=%s\\n" "$MIGRATION_COUNT" ;;',
    '  verify-staging-local) printf "STAGING_DATABASE_OK\\n" ;;',
    '  *) exit 2 ;;',
    'esac',
    '',
  ].join('\n'));
  const jar = join(directory, 'authority-pro.jar');
  writeFileSync(jar, 'synthetic packaged jar fixture\n');
  const receipt = join(directory, 'packaged-artifact.sha256');
  const digest = createHash('sha256').update(readFileSync(jar)).digest('hex');
  writeFileSync(receipt, `${digest}\n`);
  const files = {};
  for (const [name, value] of Object.entries(SECRETS)) {
    files[name] = join(directory, `${name}.secret`);
    writeFileSync(files[name], `${value}\n`);
  }
  return {
    directory,
    bin,
    psqlLog,
    javaLog,
    migrationCountFile,
    java,
    jar,
    receipt,
    files,
    credentials: {
      runtime: `${SECRETS.runtime}\n`,
      migrator: `${SECRETS.migrator}\n`,
      provisioner: `${SECRETS.provisioner}\n`,
      backup: `${SECRETS.backup}\n`,
    },
  };
}

function prepareArguments(ws, overrides = {}) {
  const values = {
    port: '5432',
    java: ws.java,
    jar: ws.jar,
    receipt: ws.receipt,
    runtime: ws.files.runtime,
    migrator: ws.files.migrator,
    provisioner: ws.files.provisioner,
    backup: ws.files.backup,
    ...overrides,
  };
  return [
    'prepare',
    '--port', values.port,
    '--runtime-file', posixPath(values.runtime),
    '--migrator-file', posixPath(values.migrator),
    '--provisioner-file', posixPath(values.provisioner),
    '--backup-file', posixPath(values.backup),
    '--java', posixPath(values.java),
    '--jar', posixPath(values.jar),
    '--receipt', posixPath(values.receipt),
  ];
}

function verifyArguments(ws, overrides = {}) {
  const values = {
    port: '5432',
    java: ws.java,
    jar: ws.jar,
    receipt: ws.receipt,
    runtime: ws.files.runtime,
    ...overrides,
  };
  return [
    'verify',
    '--port', values.port,
    '--runtime-file', posixPath(values.runtime),
    '--java', posixPath(values.java),
    '--jar', posixPath(values.jar),
    '--receipt', posixPath(values.receipt),
  ];
}

function run(ws, args, env = {}) {
  return spawnSync('sh', [script, ...args], {
    encoding: 'utf8',
    timeout: 30000,
    env: {
      ...process.env,
      PATH: `${posixPath(ws.bin)}${delimiter}${process.env.PATH}`,
      FAKE_LOG: posixPath(ws.psqlLog),
      ...env,
    },
  });
}

test('accepts only prepare/verify with explicit bounded arguments', (t) => {
  const ws = workspace(t);
  const invalid = [
    [[], /ARGUMENTS_INVALID/],
    [['drop'], /ARGUMENTS_INVALID/],
    [prepareArguments(ws, { port: '0' }), /STAGING_PORT_INVALID/],
    [prepareArguments(ws, { port: '65536' }), /STAGING_PORT_INVALID/],
    [prepareArguments(ws, { port: '01' }), /STAGING_PORT_INVALID/],
    [prepareArguments(ws, { port: 'abc' }), /STAGING_PORT_INVALID/],
    [prepareArguments(ws, { runtime: 'relative.secret' }), /STAGING_PATH_INVALID/],
    [[...prepareArguments(ws), '--unknown', 'x'], /ARGUMENTS_INVALID/],
    [verifyArguments(ws).concat(['--migrator-file', posixPath(ws.files.migrator)]), /ARGUMENTS_INVALID/],
  ];
  for (const [args, expected] of invalid) {
    const result = run(ws, args);
    assert.equal(result.status, 2, result.stderr);
    assert.match(result.stderr, expected);
    assert.equal(result.stdout, '');
    assert.ok(!result.stderr.includes(ws.directory));
  }
  assert.equal(existsSync(ws.psqlLog), false);
});

test('refuses non-root execution and unsafe artifacts before any database call', (t) => {
  const ws = workspace(t);
  const nonRoot = run(ws, prepareArguments(ws), { FAKE_UID: '1000' });
  assert.equal(nonRoot.status, 2);
  assert.match(nonRoot.stderr, /STAGING_PRIVILEGE_REQUIRED/);
  assert.equal(existsSync(ws.psqlLog), false);
  writeFileSync(ws.receipt, `${'0'.repeat(64)}\n`);
  const drift = run(ws, prepareArguments(ws));
  assert.equal(drift.status, 2);
  assert.match(drift.stderr, /STAGING_ARTIFACT_DRIFT/);
  assert.equal(existsSync(ws.psqlLog), false);
  assert.equal(existsSync(ws.javaLog), false);
});

test('rejects credential files outside the bounded single-line UTF-8 contract', (t) => {
  const ws = workspace(t);
  const cases = [
    ['missing', null, /STAGING_RUNTIME_CREDENTIAL_INVALID/, 'runtime'],
    ['empty', '', /STAGING_RUNTIME_CREDENTIAL_INVALID/, 'runtime'],
    ['embedded-lf', 'abc\ndef\n', /STAGING_RUNTIME_CREDENTIAL_INVALID/, 'runtime'],
    ['nul', Buffer.from([0x61, 0x00, 0x62]), /STAGING_RUNTIME_CREDENTIAL_INVALID/, 'runtime'],
    ['invalid-utf8', Buffer.from([0xff, 0xfe, 0x61]), /STAGING_RUNTIME_CREDENTIAL_INVALID/, 'runtime'],
    ['oversize', 'a'.repeat(4097), /STAGING_RUNTIME_CREDENTIAL_INVALID/, 'runtime'],
    ['over-256', 'a'.repeat(257), /STAGING_RUNTIME_CREDENTIAL_INVALID/, 'runtime'],
    ['migrator-bad', 'bad\nvalue\n', /STAGING_MIGRATOR_CREDENTIAL_INVALID/, 'migrator'],
  ];
  for (const [name, value, expected, fileKey] of cases) {
    const file = ws.files[fileKey];
    const original = readFileSync(file);
    if (value === null) rmSync(file);
    else writeFileSync(file, value);
    const args = prepareArguments(ws);
    if (fileKey !== 'runtime') writeFileSync(ws.files.runtime, ws.credentials.runtime);
    const result = run(ws, args);
    writeFileSync(file, original);
    assert.equal(result.status, 2, `${name}: ${result.stderr}`);
    assert.match(result.stderr, expected, name);
    assert.ok(!result.stdout.includes(ws.directory) && !result.stderr.includes(ws.directory), name);
    assert.equal(existsSync(ws.psqlLog), false, name);
  }
});

test('prepare creates the hosted staging database, migrates and verifies runtime without leaking secrets', (t) => {
  const ws = workspace(t);
  const result = run(ws, prepareArguments(ws), {
    FAKE_RUN_MODE: 'prepare',
    FAKE_TARGET_MODE: 'absent',
  });
  assert.equal(result.status, 0, result.stderr);
  assert.equal(
    result.stdout.trim(),
    'STAGING_HOSTED_BOOTSTRAP_OK target=authority_pro_staging port=5432 created=true migrations=14 history=14 runtime_verified=true');
  assert.equal(result.stderr, '');
  const visible = `${result.stdout}${result.stderr}`;
  for (const secret of Object.values(SECRETS)) assert.ok(!visible.includes(secret));
  assert.ok(!visible.includes(ws.directory) && !visible.includes(posixPath(ws.directory)));
  const psql = readFileSync(ws.psqlLog, 'utf8');
  assert.match(psql, /CREATE_DB/);
  assert.match(psql, /ROLE_PASSWORD_MUTATION/);
  assert.match(psql, /SQL_ESCAPED_QUOTE=yes/);
  assert.doesNotMatch(psql, /PGPASSWORD=set/);
  for (const secret of Object.values(SECRETS)) assert.ok(!psql.includes(secret));
  for (const line of psql.split('\n').filter(line => line.startsWith('ARGS:'))) {
    assert.match(line, /--username=postgres/);
    assert.match(line, /--port=5432/);
    assert.match(line, /--dbname=(?:postgres|authority_pro_staging)\b/);
    assert.doesNotMatch(line, /--dbname=authority_pro(?:\s|$)/);
  }
  const java = readFileSync(ws.javaLog, 'utf8');
  assert.equal(java.match(/^MODE=/gm).length, 2);
  assert.match(java, /MODE=migrate-staging-local\nHOST=127\.0\.0\.1\nPORT=5432/);
  assert.match(java, /MODE=verify-staging-local\nHOST=127\.0\.0\.1\nPORT=5432/);
  for (const secret of Object.values(SECRETS)) assert.ok(!java.includes(secret));
  for (const line of java.split('\n').filter(line => line.startsWith('ENV_KEYS='))) {
    const keys = line.slice('ENV_KEYS='.length).split(',').filter(Boolean);
    for (const key of keys) {
      if (key.startsWith('AUTHORITY_PRO_')) {
        assert.ok(['AUTHORITY_PRO_MODE', 'AUTHORITY_PRO_DB_HOST', 'AUTHORITY_PRO_DB_PORT'].includes(key), key);
      }
    }
  }
});

test('prepare reuses only an owned marked staging database without creating it again', (t) => {
  const ws = workspace(t);
  writeFileSync(ws.migrationCountFile, '0\n');
  const result = run(ws, prepareArguments(ws), {
    FAKE_RUN_MODE: 'prepare',
    FAKE_TARGET_MODE: 'present',
  });
  assert.equal(result.status, 0, result.stderr);
  assert.match(result.stdout, /STAGING_HOSTED_BOOTSTRAP_OK target=authority_pro_staging port=5432 created=false migrations=0 history=14 runtime_verified=true/);
  const psql = readFileSync(ws.psqlLog, 'utf8');
  assert.doesNotMatch(psql, /CREATE_DB/);
  assert.equal(readFileSync(ws.javaLog, 'utf8').match(/^MODE=/gm).length, 2);
});

test('verify checks the marked target, history, roles and runtime without mutating anything', (t) => {
  const ws = workspace(t);
  const result = run(ws, verifyArguments(ws), {
    FAKE_RUN_MODE: 'verify',
    FAKE_TARGET_MODE: 'present',
  });
  assert.equal(result.status, 0, result.stderr);
  assert.equal(
    result.stdout.trim(),
    'STAGING_HOSTED_VERIFY_OK target=authority_pro_staging port=5432 history=14 runtime_verified=true');
  const visible = `${result.stdout}${result.stderr}`;
  for (const secret of Object.values(SECRETS)) assert.ok(!visible.includes(secret));
  assert.ok(!visible.includes(ws.directory) && !visible.includes(posixPath(ws.directory)));
  const psql = readFileSync(ws.psqlLog, 'utf8');
  assert.doesNotMatch(psql, /CREATE_DB|ROLE_PASSWORD_MUTATION/);
  for (const secret of Object.values(SECRETS)) assert.ok(!psql.includes(secret));
  const java = readFileSync(ws.javaLog, 'utf8');
  assert.equal(java.match(/^MODE=/gm).length, 1);
  assert.match(java, /MODE=verify-staging-local\nHOST=127\.0\.0\.1\nPORT=5432/);
});

test('verify refuses an unrecognized target marker or incomplete migration history', (t) => {
  const wrongMarkerWs = workspace(t);
  const wrongMarker = run(wrongMarkerWs, verifyArguments(wrongMarkerWs), {
    FAKE_RUN_MODE: 'verify',
    FAKE_TARGET_MODE: 'wrong-marker',
  });
  assert.equal(wrongMarker.status, 2);
  assert.match(wrongMarker.stderr, /STAGING_DATABASE_INVALID/);
  assert.equal(existsSync(wrongMarkerWs.javaLog), false);
  const badHistoryWs = workspace(t);
  const badHistory = run(badHistoryWs, verifyArguments(badHistoryWs), {
    FAKE_RUN_MODE: 'verify',
    FAKE_TARGET_MODE: 'present',
    FAKE_HISTORY: 'invalid',
  });
  assert.equal(badHistory.status, 2);
  assert.match(badHistory.stderr, /STAGING_HISTORY_INVALID/);
  assert.equal(existsSync(badHistoryWs.javaLog), false);
});

test('staging pg_hba template is staging-only, loopback-only and free of trust rules', () => {
  const hba = readFileSync(join(root, 'deploy', 'staging', 'pg_hba.conf.example'), 'utf8');
  assert.match(hba, /^local\s+all\s+postgres\s+peer$/m);
  assert.match(hba, /^local\s+all\s+all\s+reject$/m);
  for (const role of ['authority_pro_migrator', 'authority_pro_runtime', 'authority_pro_provisioner']) {
    assert.match(hba, new RegExp(`^host\\s+authority_pro_staging\\s+${role}\\s+127\\.0\\.0\\.1/32\\s+scram-sha-256$`, 'm'));
  }
  assert.match(hba, /^host\s+replication\s+authority_pro_backup\s+127\.0\.0\.1\/32\s+scram-sha-256$/m);
  assert.match(hba, /^host\s+all\s+all\s+127\.0\.0\.1\/32\s+reject$/m);
  assert.match(hba, /^host\s+all\s+all\s+::1\/128\s+reject$/m);
  const rules = hba.split('\n').filter(line => !line.trimStart().startsWith('#')).join('\n');
  assert.doesNotMatch(rules, /\btrust\b/);
  assert.doesNotMatch(rules, /\b0\.0\.0\.0\/0\b/);
  assert.doesNotMatch(rules, /^host\s+authority_pro\s/m);
  const syntax = spawnSync('sh', ['-n', script], { encoding: 'utf8' });
  assert.equal(syntax.status, 0, syntax.stderr);
});
