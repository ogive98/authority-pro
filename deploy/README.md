# Production deployment assets — PREPARED, NOT DEPLOYED

This directory holds hardened configuration examples for a future dedicated
production host. Nothing here is installed, enabled, parsed by the target
services or executed on a server. H09 (off-site host-loss drill and BKP-01
signing key) and real-volume acceptance stay excluded and deferred.

**Activation gate:** ADR-0015 option B stays in force. The main database
`authority_pro` stays at V1 and production launcher activation remains blocked
until the X-01 reopening satisfies its five recorded preconditions and is
separately signed by the owner. The templates fail closed: no launcher mode,
datasource path or secret passphrase is embedded here, and the example
environment file deliberately sets no `AUTHORITY_PRO_MODE`. On 2026-12-30 a
local staging precursor was implemented and tested locally in the Authority Pro
launcher (`AUTHORITY_PRO_MODE=staging`, fixed `authority_pro_staging` database,
loopback host and explicit port, credential files, HTTPS public URL and exact
proxy allow-list, pre-Spring verification, locked production Spring profile)
and the OIDC client secret can be delivered via
`AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE`; these are local tests only, the
templates here are unchanged, no staging execution occurred,
`AUTHORITY_PRO_MODE=production` still fails closed with `MODE_INVALID`, and
hardening gates G1–G8 remain NOT MET/DEFERRED under ADR-0015 option B.
Remote CI evidence for this local precursor: commit `ec3adce` was pushed to
`origin main` on 2026-12-30 and Foundation run `52695091948` at `ec3adce`
passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`;
backend log reports 610 unit, architecture and contract tests and 8 packaged
integration tests); this remote run does not deploy, execute staging or change
any gate. The local-only bootstrap commit `eb43e1b` also passed Foundation run
`52709552854` at `eb43e1b` on 2026-12-30 (all five jobs; backend log reports
612 unit, architecture and contract tests and 8 packaged integration tests),
without deploying or executing staging. The packaged staging launcher was
also smoke-tested locally against fixed `authority_pro_staging` on 2026-12-30
(liveness 200, expected readiness 503, OIDC disabled, HSTS/Secure cookie
headers via a trusted loopback proxy; runtime credential file removed after
the run), with no hosted staging contact; these templates are unchanged.

## File map

| Path | Purpose |
|---|---|
| `nginx/authority-pro.conf.example` | TLS termination, HTTP-to-HTTPS redirect, static Angular bundle, `/api/` proxy, document CSP placeholder, hidden-file/actuator denial |
| `systemd/authority-pro.service.example` | Hardened service unit template for a future activation (dedicated user, read-only filesystem, credential files, no capabilities) |
| `systemd/authority-pro.env.example` | Non-secret environment template (public URL, proxy allow-list, worker id, credential paths only) |
| `postgres/postgresql-16-pitr.conf.example` | Dedicated PostgreSQL 16.16 settings for WAL archiving and restore |
| `postgres/pg_hba.conf.example` | Loopback-only, role-specific `scram-sha-256` rules; no trust rule |
| `postgres/bootstrap-roles.sql.example` | Role/template bootstrap matching the launcher verification contract (no plaintext password) |
| `postgres/wal-push.sh.example` | Fail-closed, no-overwrite WAL archive command with checksum sidecar |
| `postgres/wal-fetch.sh.example` | Fail-closed restore command verifying the checksum sidecar |
| `postgres/base-backup.sh.example` | Physical base backup using `pg_basebackup` with manifest checksums, atomic publication and no overwrite |
| `postgres/wal-health.sql.example` | Read-only `pg_stat_archiver` / current WAL age health check |
| `systemd/authority-pro-base-backup.service.example` + `.timer.example` | Prepared daily base-backup units (not enabled) |
| `observability/*` | Existing Prometheus scrape template, 27 alert rules (infrastructure, runtime and inert bootstrap W2/W5) and loopback Alertmanager routing template; none deployed |
| `staging/authority-pro-staging.env.example` | Non-secret staging launcher environment template (prepared, not installed) |
| `staging/authority-pro-staging.service.example` | Hardened staging systemd unit template with `LoadCredential` entries (prepared, not installed) |
| `staging/bootstrap-authority-pro-staging.sh.example` | Prepared POSIX hosted staging DB bootstrap/verification template for fixed `authority_pro_staging` (root + local peer admin, credential files, role/marker/history checks, packaged migrate/verify); fake-tool tests only, NOT EXECUTED |
| `staging/pg_hba.conf.example` | Prepared loopback-only SCRAM-SHA-256 `pg_hba` template for the staging cluster targeting only `authority_pro_staging`; no `trust` rule, no `authority_pro` database |
| `staging/provision-staging-host.sh.example` | Prepared root-run provisioning template for the dedicated staging host (PostgreSQL 16, TLS reverse proxy, systemd unit, directories); shell-syntax and content assertions only, NOT EXECUTED, never enables or starts `authority-pro-staging` |
| `staging/nginx-authority-pro-staging.conf.example` | Prepared staging-only TLS reverse proxy template with `app.staging.example` and CSP hash placeholders, TLS 1.2/1.3, HTTPS redirect and loopback `/api/` proxy; rendered by the provisioning template, NOT INSTALLED |
| `staging/postgresql-staging.conf.example` | Prepared loopback-only PostgreSQL 16 settings template for `authority_pro_staging` with `scram-sha-256`, no external listener and no production database; NOT INSTALLED |

## Secret handling contract

- No password, passphrase, token, private key or TLS key material belongs in
  this repository, in an environment variable, in a command-line argument or
  in an evidence file.
- The systemd unit uses `LoadCredential=` to expose each secret as a read-only
  file under `${CREDENTIALS_DIRECTORY}` (mode `0400`, owned by the service
  user). Source files under `/etc/authority-pro/secrets/` are root-owned,
  mode `0600`, on a filesystem readable only by root.
- The environment file carries only non-secret coordinates (`AUTHORITY_PRO_*`
  URL, proxy allow-list, worker id, loopback host/port and credential *names*).
  The launcher's existing override allow-list refuses `SPRING_*`, `SERVER_*`,
  `PG*`, `JDBC_*`, `HIKARI_*` and unknown `AUTHORITY_PRO_*` keys.
- TLS private keys stay root-owned `0600` at
  `/etc/authority-pro/tls/privkey.pem`; the nginx master process reads them
  before dropping privileges.
- Database role secrets are separate per role (runtime, migrator, provisioner,
  backup), generated off-host, stored in the operator's secret store and
  rotated by replacing the credential file before restarting the consumer.
- Backup passphrases follow `docs/15-FOUNDATION-9.5/phase-8/00-BACKUP-RESTORE-RUNBOOK.md`
  (masked prompt, owner password manager, sealed off-site escrow; never on the
  server or in logs).
- The future production launcher must read credential files only (absolute
  regular files, no symlinks, bounded UTF-8, no echoed values). The local
  staging launcher already follows this credential-file contract for the
  runtime database password and OIDC client secret and refuses environment
  secrets in staging mode; it is locally tested only and remains unqualified on
  staging. On 2026-12-30 the local-only staging bootstrap tool
  (`npm run staging:bootstrap` / `npm run staging:verify`) was executed on the
  fixed local `authority_pro_staging` database only (V1–V14,
  runtime-verified); it targets only the `postgres` catalog and
  `authority_pro_staging`, never `authority_pro`, and does not provide a
  hosted staging procedure. On 2026-12-31 a separate owner go added the
  prepared hosted staging procedure template `deploy/staging/bootstrap-authority-pro-staging.sh.example`
  and loopback `deploy/staging/pg_hba.conf.example`; it is staging-only,
  tested locally with fake tools only and NOT EXECUTED on any host, database
  or container (it targets only `authority_pro_staging`, requires root with
  local `runuser -u postgres` peer access and root-owned per-role credential
  files, and is not authorized for hosted use by this README). On 2026-12-31 a
  separate owner go also prepared the host provisioning model
  `deploy/staging/provision-staging-host.sh.example` with
  `deploy/staging/nginx-authority-pro-staging.conf.example` and
  `deploy/staging/postgresql-staging.conf.example`; these are static-tested
  templates only, NOT EXECUTED, and install no package, unit, certificate,
  secret or service. Local
  development modes keep their existing bounded-stdin secret path and
  main-database guard.

## Deployment gates

The complete gate list and stop conditions are in
`docs/19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md`. In summary, no
production deployment can proceed until:

1. The owner signs the ADR-0015 X-01 reopening after all five preconditions
   (restore drill evidence, Flyway validate/checksum audit, migration on a copy
   plus full security suite, timed rollback plan, signed approval).
2. A production launcher activation is implemented and qualified; the current
   launcher still refuses a production mode.
3. Secrets, TLS termination, proxy trust and the CSP hash are installed and
   verified on a disposable staging host (not the production host).
4. A Standard/PITR restore has been timed and verified in an isolated
   environment, with off-host archive transfer evidenced; real-volume
   acceptance remains a separate owner-authorized drill.
5. Backup cadence, archive monitoring, rollback and incident procedures are
   signed off, and H09 remains explicitly tracked as a deferred precondition to
   any production opening.
