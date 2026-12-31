import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const read = path => readFileSync(join(root, path), 'utf8');

test('nginx template terminates TLS, forwards to loopback and denies private paths', () => {
  const config = read('deploy/nginx/authority-pro.conf.example');
  assert.match(config, /server_tokens off;/);
  assert.match(config, /return 301 https:\/\/\$host\$request_uri;/);
  assert.match(config, /listen 443 ssl;/);
  assert.match(config, /ssl_protocols TLSv1\.2 TLSv1\.3;/);
  assert.match(config, /ssl_session_tickets off;/);
  assert.match(config, /add_header Strict-Transport-Security "max-age=15768000" always;/);
  assert.match(config, /add_header X-Frame-Options "DENY" always;/);
  assert.match(config, /add_header X-Content-Type-Options "nosniff" always;/);
  assert.match(config, /add_header Referrer-Policy "no-referrer" always;/);
  assert.match(config, /add_header Permissions-Policy "camera=\(\), geolocation=\(\), microphone=\(\), payment=\(\), usb=\(\)" always;/);
  assert.match(config, /script-src 'self' 'sha256-REPLACE_WITH_BUILD_HASH';/);
  assert.doesNotMatch(config, /script-src [^;]*unsafe-inline/);
  assert.match(config, /location \^~ \/actuator \{\s*return 404;/);
  assert.match(config, /location ~ \/\\\. \{\s*return 404;/);
  assert.match(config, /location ~\* \\\.\(\?:map\|env\|sql\|log\)\$/);
  assert.match(config, /location \/api\/ \{\s*proxy_pass http:\/\/127\.0\.0\.1:8080;/);
  assert.match(config, /proxy_set_header X-Forwarded-For \$remote_addr;/);
  assert.match(config, /proxy_set_header X-Forwarded-Proto \$scheme;/);
  assert.match(config, /proxy_set_header Forwarded "";/);
  assert.match(config, /proxy_connect_timeout 5s;/);
  assert.match(config, /proxy_read_timeout 30s;/);
});

test('systemd service template runs unprivileged with credential files and strict hardening', () => {
  const unit = read('deploy/systemd/authority-pro.service.example');
  assert.match(unit, /^User=authority-pro$/m);
  assert.match(unit, /^Group=authority-pro$/m);
  assert.match(unit, /^EnvironmentFile=\/etc\/authority-pro\/authority-pro\.env$/m);
  assert.match(unit, /^LoadCredential=runtime-password:\/etc\/authority-pro\/secrets\/runtime-password$/m);
  assert.match(unit, /^NoNewPrivileges=true$/m);
  assert.match(unit, /^PrivateTmp=true$/m);
  assert.match(unit, /^ProtectSystem=strict$/m);
  assert.match(unit, /^ProtectHome=true$/m);
  assert.match(unit, /^CapabilityBoundingSet=$/m);
  assert.match(unit, /^AmbientCapabilities=$/m);
  assert.match(unit, /^RestrictAddressFamilies=AF_INET AF_INET6 AF_UNIX$/m);
  assert.match(unit, /^TimeoutStopSec=20s$/m);
  assert.doesNotMatch(unit, /PASSWORD=|PASS=/i);
});

test('environment template carries only non-secret coordinates and stays fail-closed', () => {
  const env = read('deploy/systemd/authority-pro.env.example');
  assert.match(env, /^AUTHORITY_PRO_PUBLIC_URL=https:\/\/authority\.example$/m);
  assert.match(env, /^AUTHORITY_PRO_TRUSTED_PROXIES=127\.0\.0\.1\/32$/m);
  assert.match(env, /^AUTHORITY_PRO_WORKER_ID=authority-pro-prod-1$/m);
  assert.match(env, /^AUTHORITY_PRO_DB_HOST=127\.0\.0\.1$/m);
  assert.match(env, /^AUTHORITY_PRO_DB_PORT=5432$/m);
  assert.match(env, /^AUTHORITY_PRO_RUNTIME_PASSWORD_FILE=\/run\/credentials\//m);
  assert.match(env, /^AUTHORITY_PRO_MIGRATOR_PASSWORD_FILE=\/run\/credentials\//m);
  assert.match(env, /^AUTHORITY_PRO_PROVISIONER_PASSWORD_FILE=\/run\/credentials\//m);
  assert.doesNotMatch(env, /^AUTHORITY_PRO_MODE=/m);
  assert.doesNotMatch(env, /^[A-Z0-9_]*PASSWORD=(?!$)/m);
  assert.doesNotMatch(env, /^[A-Z0-9_]*(SECRET|TOKEN|KEY)=/m);
});

test('PostgreSQL template enables WAL archiving and restore without remote listeners', () => {
  const config = read('deploy/postgres/postgresql-16-pitr.conf.example');
  assert.match(config, /^listen_addresses = '127\.0\.0\.1'$/m);
  assert.match(config, /^password_encryption = 'scram-sha-256'$/m);
  assert.match(config, /^wal_level = 'replica'$/m);
  assert.match(config, /^archive_mode = 'on'$/m);
  assert.match(config, /^archive_command = '\/usr\/local\/lib\/authority-pro\/wal-push\.sh %p %f'$/m);
  assert.match(config, /^archive_timeout = '60s'$/m);
  assert.match(config, /^max_wal_senders = 3$/m);
  assert.match(config, /^# restore_command = '\/usr\/local\/lib\/authority-pro\/wal-fetch\.sh %f %p'$/m);
  assert.doesNotMatch(config, /trust/);
});

test('pg_hba template is loopback-only and role-specific with no trust rule', () => {
  const hba = read('deploy/postgres/pg_hba.conf.example');
  assert.match(hba, /^local\s+all\s+postgres\s+peer$/m);
  assert.match(hba, /^local\s+all\s+all\s+reject$/m);
  for (const role of ['authority_pro_runtime', 'authority_pro_migrator', 'authority_pro_provisioner']) {
    assert.match(hba, new RegExp(`^host\\s+authority_pro\\s+${role}\\s+127\\.0\\.0\\.1/32\\s+scram-sha-256$`, 'm'));
  }
  assert.match(hba, /^host\s+replication\s+authority_pro_backup\s+127\.0\.0\.1\/32\s+scram-sha-256$/m);
  assert.match(hba, /^host\s+all\s+all\s+127\.0\.0\.1\/32\s+reject$/m);
  assert.match(hba, /^host\s+all\s+all\s+::1\/128\s+reject$/m);
  const hbaRules = hba.split('\n').filter(line => !line.trimStart().startsWith('#')).join('\n');
  assert.doesNotMatch(hbaRules, /\btrust\b/);
  assert.doesNotMatch(hba, /\b0\.0\.0\.0\/0\b/);
});

test('role bootstrap template matches the launcher contract without plaintext passwords', () => {
  const sql = read('deploy/postgres/bootstrap-roles.sql.example');
  assert.match(sql, /CREATE ROLE authority_pro_owner NOLOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS;/);
  assert.match(sql, /CREATE ROLE authority_pro_migrator LOGIN .* CONNECTION LIMIT 2;/);
  assert.match(sql, /CREATE ROLE authority_pro_runtime LOGIN .* CONNECTION LIMIT 5;/);
  assert.match(sql, /CREATE ROLE authority_pro_provisioner LOGIN .* CONNECTION LIMIT 1;/);
  assert.match(sql, /CREATE ROLE authority_pro_backup LOGIN .* REPLICATION NOBYPASSRLS CONNECTION LIMIT 2;/);
  assert.match(sql, /GRANT authority_pro_owner TO authority_pro_migrator WITH INHERIT FALSE, SET TRUE;/);
  assert.match(sql, /ALTER ROLE authority_pro_runtime PASSWORD :'runtime_verifier';/);
  assert.match(sql, /ALTER ROLE authority_pro_provisioner PASSWORD :'provisioner_verifier';/);
  assert.match(sql, /CREATE DATABASE authority_pro OWNER authority_pro_owner CONNECTION LIMIT 12;/);
  assert.match(sql, /REVOKE ALL ON DATABASE authority_pro FROM PUBLIC;/);
  assert.doesNotMatch(sql, /PASSWORD '([^']+)'/);
});

test('WAL archive and restore scripts fail closed and are valid POSIX shell', () => {
  for (const file of ['wal-push.sh.example', 'wal-fetch.sh.example', 'base-backup.sh.example']) {
    const path = join(root, 'deploy/postgres', file);
    const text = read(`deploy/postgres/${file}`);
    assert.ok(text.startsWith('#!/bin/sh\n'), `${file} must start with a shebang`);
    assert.match(text, /^set -eu$/m, `${file} must fail closed`);
    assert.match(text, /^umask 077$/m, `${file} must restrict permissions`);
    assert.doesNotMatch(text, /PGPASSWORD=|PASSWORD=|--password/);
    const check = spawnSync('sh', ['-n', path], { encoding: 'utf8' });
    if (check.error && check.error.code === 'ENOENT') continue;
    assert.equal(check.status, 0, `${file} shell syntax: ${check.stderr}`);
  }
  const push = read('deploy/postgres/wal-push.sh.example');
  assert.match(push, /grep -Eq '\^\[0-9A-F\]\{24\}/);
  assert.match(push, /sha256sum/);
  assert.match(push, /ln "\$tmp"/);
  assert.match(push, /cmp -s "\$src" "\$final"/);
  assert.match(push, /AUTHORITY_PRO_WAL_ARCHIVE:-\/mnt\/authority-pro-wal-archive/);
  const fetch = read('deploy/postgres/wal-fetch.sh.example');
  assert.match(fetch, /\[ ! -e "\$target" \] && \[ ! -L "\$target" \] \|\| exit 1/);
  assert.match(fetch, /expected=\$\(cat "\$sidecar"\)/);
  assert.match(fetch, /\[ "\$copied" = "\$expected" \] \|\| exit 1/);
  const base = read('deploy/postgres/base-backup.sh.example');
  assert.match(base, /--wal-method=stream/);
  assert.match(base, /--manifest-checksums=SHA256/);
  assert.match(base, /--no-password/);
  assert.match(base, /\[ ! -e "\$final" \] && \[ ! -e "\$meta" \] \|\| exit 1/);
  assert.match(base, /PGPASSFILE="\$CREDENTIALS_DIRECTORY\/pgpass"/);
});

test('prepared backup units and WAL health check remain unenabled and read-only', () => {
  const service = read('deploy/systemd/authority-pro-base-backup.service.example');
  assert.match(service, /^Type=oneshot$/m);
  assert.match(service, /^LoadCredential=pgpass:\/etc\/authority-pro\/secrets\/pgpass-backup$/m);
  assert.match(service, /^ReadWritePaths=\/mnt\/authority-pro-backup\/base$/m);
  assert.match(service, /^UMask=0077$/m);
  assert.doesNotMatch(service, /PASSWORD=|PASS=/i);
  const timer = read('deploy/systemd/authority-pro-base-backup.timer.example');
  assert.match(timer, /^OnCalendar=\*-\*-\* 02:00:00 UTC$/m);
  assert.match(timer, /^Persistent=true$/m);
  assert.match(timer, /^Unit=authority-pro-base-backup\.service$/m);
  const health = read('deploy/postgres/wal-health.sql.example');
  assert.match(health, /FROM pg_stat_archiver/);
  assert.match(health, /archive_age_seconds/);
  assert.match(health, /interval '5 minutes'/);
  assert.match(health, /FROM pg_ls_archive_statusdir\(\)/);
});

test('staging environment template is fail-closed, non-secret and staging-only', () => {
  const env = read('deploy/staging/authority-pro-staging.env.example');
  const entries = env.split(/\r?\n/)
    .filter(line => line.trim() !== '' && !line.trim().startsWith('#'))
    .map(line => line.split('=')[0]);
  const allowed = new Set([
    'AUTHORITY_PRO_MODE',
    'AUTHORITY_PRO_DB_HOST',
    'AUTHORITY_PRO_DB_PORT',
    'AUTHORITY_PRO_RUNTIME_PASSWORD_FILE',
    'AUTHORITY_PRO_PUBLIC_URL',
    'AUTHORITY_PRO_TRUSTED_PROXIES',
    'AUTHORITY_PRO_WORKER_ID',
    'AUTHORITY_PRO_OIDC_ISSUER',
    'AUTHORITY_PRO_OIDC_CLIENT_ID',
    'AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE',
    'AUTHORITY_PRO_OIDC_REDIRECT_URI',
    'AUTHORITY_PRO_OIDC_WEB_ORIGIN',
    'AUTHORITY_PRO_OIDC_EDITION',
    'AUTHORITY_PRO_OIDC_AUDIENCE',
  ]);
  for (const key of entries) assert.ok(allowed.has(key), `unexpected staging env key ${key}`);
  assert.match(env, /^AUTHORITY_PRO_MODE=staging$/m);
  assert.match(env, /^AUTHORITY_PRO_PUBLIC_URL=https:\/\/app\.staging\.example$/m);
  assert.match(env, /^AUTHORITY_PRO_TRUSTED_PROXIES=127\.0\.0\.1\/32$/m);
  assert.match(env, /^AUTHORITY_PRO_WORKER_ID=authority-pro-staging-1$/m);
  assert.match(env, /^AUTHORITY_PRO_DB_HOST=127\.0\.0\.1$/m);
  assert.match(env, /^AUTHORITY_PRO_DB_PORT=5432$/m);
  assert.match(env, /^AUTHORITY_PRO_RUNTIME_PASSWORD_FILE=\/run\/credentials\/authority-pro-staging\.service\/runtime-password$/m);
  assert.match(env, /^AUTHORITY_PRO_OIDC_ISSUER=https:\/\/cc\.staging\.example$/m);
  assert.match(env, /^AUTHORITY_PRO_OIDC_CLIENT_ID=authority-pro-staging$/m);
  assert.match(env, /^AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE=\/run\/credentials\/authority-pro-staging\.service\/oidc-client-secret$/m);
  assert.match(env, /^AUTHORITY_PRO_OIDC_REDIRECT_URI=https:\/\/app\.staging\.example\/api\/v1\/auth\/oidc\/callback$/m);
  assert.match(env, /^AUTHORITY_PRO_OIDC_WEB_ORIGIN=https:\/\/app\.staging\.example$/m);
  assert.match(env, /^AUTHORITY_PRO_OIDC_EDITION=pro$/m);
  assert.match(env, /^AUTHORITY_PRO_OIDC_AUDIENCE=authority-control-center$/m);
  assert.doesNotMatch(env, /^AUTHORITY_PRO_DATABASE=/m);
  assert.doesNotMatch(env, /^AUTHORITY_PRO_OIDC_CLIENT_SECRET=/m);
  assert.doesNotMatch(env, /^AUTHORITY_PRO_(?:MIGRATOR|PROVISIONER)_PASSWORD_FILE=/m);
  assert.doesNotMatch(env, /^[A-Z0-9_]*PASSWORD=(?!$)/m);
  assert.doesNotMatch(env, /^[A-Z0-9_]*(SECRET|TOKEN|KEY)=/m);
});

test('staging systemd template stays unprivileged with credential files and strict hardening', () => {
  const unit = read('deploy/staging/authority-pro-staging.service.example');
  assert.match(unit, /^Description=.*staging.*$/mi);
  assert.match(unit, /^User=authority-pro$/m);
  assert.match(unit, /^Group=authority-pro$/m);
  assert.match(unit, /^EnvironmentFile=\/etc\/authority-pro\/authority-pro-staging\.env$/m);
  assert.match(unit, /^ConditionPathExists=\/etc\/authority-pro\/authority-pro-staging\.env$/m);
  assert.match(unit, /^LoadCredential=runtime-password:\/etc\/authority-pro\/secrets\/staging\/runtime-password$/m);
  assert.match(unit, /^LoadCredential=oidc-client-secret:\/etc\/authority-pro\/secrets\/staging\/oidc-client-secret$/m);
  assert.match(unit, /^ExecStart=\/opt\/authority-pro\/runtime\/bin\/java .*-jar \/opt\/authority-pro\/backend\/authority-pro\.jar$/m);
  for (const directive of [
    'NoNewPrivileges=true',
    'PrivateTmp=true',
    'PrivateDevices=true',
    'ProtectSystem=strict',
    'ProtectHome=true',
    'ProtectKernelTunables=true',
    'ProtectKernelModules=true',
    'ProtectControlGroups=true',
    'ProtectClock=true',
    'ProtectHostname=true',
    'ProtectProc=invisible',
    'RestrictSUIDSGID=true',
    'RestrictRealtime=true',
    'RestrictNamespaces=true',
    'LockPersonality=true',
    'MemoryDenyWriteExecute=true',
    'CapabilityBoundingSet=',
    'AmbientCapabilities=',
    'RestrictAddressFamilies=AF_INET AF_INET6 AF_UNIX',
    'ReadWritePaths=/var/log/authority-pro',
    'TimeoutStopSec=20s',
  ]) {
    assert.ok(unit.includes(`\n${directive}\n`), `missing staging hardening ${directive}`);
  }
  assert.doesNotMatch(unit, /PASSWORD=|PASS=/i);
});

test('deployment README records no-secret handling and the activation gate', () => {
  const readme = read('deploy/README.md');
  assert.match(readme, /PREPARED, NOT DEPLOYED/);
  assert.match(readme, /ADR-0015/);
  assert.match(readme, /LoadCredential=/);
  assert.match(readme, /belongs in\s+this repository, in an environment variable/);
  assert.match(readme, /H09/);
});
