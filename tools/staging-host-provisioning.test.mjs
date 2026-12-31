import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const read = path => readFileSync(join(root, path), 'utf8');

test('host provisioning template is POSIX shell, guarded and never starts the staging service', () => {
  const scriptPath = join(root, 'deploy', 'staging', 'provision-staging-host.sh.example');
  const script = readFileSync(scriptPath, 'utf8');
  assert.ok(script.startsWith('#!/bin/sh\n'));
  assert.match(script, /^set -eu$/m);
  assert.match(script, /^umask 077$/m);
  assert.match(script, /STAGING_HOST_PROVISIONING_REFUSED/);
  assert.match(script, /--app-host/);
  assert.match(script, /--csp-hash/);
  assert.match(script, /--db-port/);
  assert.match(script, /ubuntu:24\.04\|debian:12/);
  assert.match(script, /postgresql-16 postgresql-client-16 nginx openssl ca-certificates/);
  assert.match(script, /psql --version \| grep -Eq '\^psql \\\(PostgreSQL\\\) 16\\\.'/);
  assert.match(script, /install -m 0640 -o root -g postgres "\$RENDER_TMP" "\$PG_CONF"/);
  assert.match(script, /install -m 0640 -o root -g postgres "\$PG_HBA_TEMPLATE" "\$PG_HBA_DEST"/);
  assert.match(script, /install -m 0644 -o root -g root "\$UNIT_TEMPLATE" "\$UNIT_DEST"/);
  assert.match(script, /nginx -t \|\| fail NGINX_CONFIG_INVALID/);
  assert.match(script, /systemctl enable postgresql/);
  assert.match(script, /systemctl restart postgresql/);
  assert.match(script, /systemctl daemon-reload/);
  assert.match(script, /authority_pro_staging=not_started/);
  assert.doesNotMatch(script, /systemctl\s+(?:enable|start|restart|reload)\s+[^\n]*authority-pro-staging/);
  assert.doesNotMatch(script, /PASSWORD=|PASS=|--password|openssl rand/);
  assert.doesNotMatch(script, /deploy\/postgres\//);
  assert.doesNotMatch(script, /\bauthority_pro\b(?!_staging)/);
  const syntax = spawnSync('sh', ['-n', scriptPath], { encoding: 'utf8' });
  if (syntax.error && syntax.error.code === 'ENOENT') return;
  assert.equal(syntax.status, 0, `provisioning shell syntax: ${syntax.stderr}`);
});

test('staging reverse proxy template terminates TLS and forwards only to loopback', () => {
  const config = read('deploy/staging/nginx-authority-pro-staging.conf.example');
  assert.match(config, /server_tokens off;/);
  assert.match(config, /server_name app\.staging\.example;/);
  assert.match(config, /return 301 https:\/\/\$host\$request_uri;/);
  assert.match(config, /listen 443 ssl;/);
  assert.match(config, /ssl_certificate\s+\/etc\/authority-pro\/tls\/fullchain\.pem;/);
  assert.match(config, /ssl_certificate_key\s+\/etc\/authority-pro\/tls\/privkey\.pem;/);
  assert.match(config, /ssl_protocols TLSv1\.2 TLSv1\.3;/);
  assert.match(config, /ssl_session_tickets off;/);
  assert.match(config, /add_header Strict-Transport-Security "max-age=15768000" always;/);
  assert.match(config, /add_header X-Frame-Options "DENY" always;/);
  assert.match(config, /add_header X-Content-Type-Options "nosniff" always;/);
  assert.match(config, /add_header Referrer-Policy "no-referrer" always;/);
  assert.match(config, /script-src 'self' 'sha256-REPLACE_WITH_BUILD_HASH';/);
  assert.doesNotMatch(config, /script-src [^;]*unsafe-inline/);
  assert.match(config, /location \^~ \/actuator \{\s*return 404;/);
  assert.match(config, /location ~ \/\\\. \{\s*return 404;/);
  assert.match(config, /location \/api\/ \{\s*proxy_pass http:\/\/127\.0\.0\.1:8080;/);
  assert.match(config, /proxy_set_header X-Forwarded-For \$remote_addr;/);
  assert.match(config, /proxy_set_header X-Forwarded-Proto \$scheme;/);
  assert.match(config, /proxy_set_header Forwarded "";/);
  assert.doesNotMatch(config, /authority\.example/);
  assert.doesNotMatch(config, /0\.0\.0\.0|listen\s+\*:/);
});

test('staging PostgreSQL template stays loopback-only with SCRAM and no production database', () => {
  const config = read('deploy/staging/postgresql-staging.conf.example');
  assert.match(config, /^listen_addresses = '127\.0\.0\.1'$/m);
  assert.match(config, /^port = 5432$/m);
  assert.match(config, /^password_encryption = 'scram-sha-256'$/m);
  assert.match(config, /^ssl = off$/m);
  assert.match(config, /^max_connections = 40$/m);
  assert.match(config, /^wal_level = 'replica'$/m);
  assert.match(config, /^max_wal_senders = 3$/m);
  assert.match(config, /^log_statement = 'none'$/m);
  const active = config.split(/\r?\n/)
    .filter(line => !line.trim().startsWith('#'))
    .join('\n');
  assert.doesNotMatch(active, /\btrust\b/i);
  assert.doesNotMatch(active, /\bauthority_pro\b/);
  assert.doesNotMatch(active, /listen_addresses\s*=\s*'\*'|archive_command|wal_push/);
  const hba = read('deploy/staging/pg_hba.conf.example');
  const hbaRules = hba.split(/\r?\n/)
    .filter(line => !line.trim().startsWith('#'))
    .join('\n');
  assert.match(hbaRules, /^host\s+authority_pro_staging\s+authority_pro_migrator\s+127\.0\.0\.1\/32\s+scram-sha-256$/m);
  assert.match(hbaRules, /^host\s+authority_pro_staging\s+authority_pro_runtime\s+127\.0\.0\.1\/32\s+scram-sha-256$/m);
  assert.match(hbaRules, /^host\s+authority_pro_staging\s+authority_pro_provisioner\s+127\.0\.0\.1\/32\s+scram-sha-256$/m);
  assert.doesNotMatch(hbaRules, /\btrust\b|^host\s+authority_pro\s/m);
});

test('host provisioning templates are wired consistently and documented as not executed', () => {
  const script = read('deploy/staging/provision-staging-host.sh.example');
  for (const template of [
    'nginx-authority-pro-staging.conf.example',
    'postgresql-staging.conf.example',
    'pg_hba.conf.example',
    'authority-pro-staging.service.example',
  ]) {
    assert.ok(script.includes(template), `missing template reference ${template}`);
  }
  assert.ok(script.includes('/etc/postgresql/16/main/conf.d/authority-pro-staging.conf'));
  assert.ok(script.includes('/etc/postgresql/16/main/pg_hba.conf'));
  assert.ok(script.includes('/etc/nginx/sites-available/authority-pro-staging.conf'));
  assert.ok(script.includes('/etc/authority-pro/tls/fullchain.pem'));
  assert.ok(script.includes('/etc/authority-pro/tls/privkey.pem'));
  assert.ok(script.includes('/etc/authority-pro/authority-pro-staging.env'));
  const env = read('deploy/staging/authority-pro-staging.env.example');
  assert.match(env, /^AUTHORITY_PRO_DB_PORT=5432$/m);
  const unit = read('deploy/staging/authority-pro-staging.service.example');
  assert.match(unit, /^EnvironmentFile=\/etc\/authority-pro\/authority-pro-staging\.env$/m);
  const readme = read('deploy/README.md');
  assert.match(readme, /provision-staging-host\.sh\.example/);
  assert.match(readme, /nginx-authority-pro-staging\.conf\.example/);
  assert.match(readme, /postgresql-staging\.conf\.example/);
  assert.match(readme, /NOT EXECUTED/);
});
