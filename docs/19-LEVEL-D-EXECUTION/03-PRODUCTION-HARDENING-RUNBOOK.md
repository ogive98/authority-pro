# Production hardening runbook — prepared, not deployed (P4)

**Decision status:** PREPARATION ONLY — no new decision is taken here.
[ADR-0015](../adr/ADR-0015-main-database-level.md) option B stays in force:
the main database `authority_pro` stays at V1 and production launcher
activation remains blocked until a separate owner reopening satisfies the five
preconditions of the X-01 revisit brief. Deployment remains NOT APPROVED, NOT
IMPLEMENTED and NOT VERIFIED.

**Delivery status:** P4 preparation landed in the repository on 2026-12-24
under the owner instruction "fait tt apart le H09 pour passer a la production
proproment" and the recorded answer "Préparer sans déployer" (prepare without
deploying), with Standard/PITR now and real-volume acceptance withheld. This
runbook and the files under `deploy/` are templates and local tooling only:
nothing was installed, enabled, deployed, activated or executed against a
server, the shared workstation PostgreSQL cluster, the dedicated
`authority-pro-postgres` container or the main database. The Standard/PITR
design was validated on disposable, network-isolated PostgreSQL 16.16
containers; no production archive, WAL stream, backup base or monitoring
target exists. H09 remains excluded and deferred; Level D exit evidence stayed NOT MET
through P4 and is now recorded at bounded-implementation level in the
[Level D exit evidence and release record](04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md).

**Document validation status:** local documentation validation reported 0
errors (130 documents, 1724 links, 12 diagrams) and root `npm test` passed
428/428. Remote qualification is recorded in the P4 record of the decision
record after CI runs.

## 1. Scope and guardrails

This runbook covers the P4 increment of the authorized production-readiness
programme: production profile configuration, TLS and reverse-proxy templates,
secret handling, deployment gates and runbooks, and the Standard/PITR design
with disposable validation of WAL archiving and point-in-time recovery.

Guardrails that remain binding:

- **No deployment or activation:** no server, production environment,
  production host, systemd unit, nginx instance, PostgreSQL production cluster
  or container was installed, enabled, started or modified.
- **Main database untouched:** `authority_pro` stays at V1; no migration,
  backup, restore, role creation or connection was run against it. The
  launcher still refuses a production mode and the example environment file
  deliberately leaves `AUTHORITY_PRO_MODE` unset, so a deployment with the
  template fails closed with `MODE_REQUIRED`.
- **No other project container or database touched:** the shared workstation
  PostgreSQL cluster, `authority-pro-postgres` and other project containers
  were not used for P4 validation. The PITR validation tool uses only its own
  ephemeral `authority-pro-pitr-*` containers on `--network none`.
- **No secret materialized or printed:** no database password, TLS key, backup
  passphrase, token or signing key was generated, stored or written in this
  increment.
- **H09 excluded and deferred:** the off-site host-loss recovery drill and the
  BKP-01 production signing key stay deferred under the closure decision brief
  D1 option B and remain required before any production opening.
- **Real-volume acceptance withheld:** Standard RPO 15 min and RTO 1 h remain
  conditional under [ADR-0016](../adr/ADR-0016-backup-recovery-targets.md);
  real-volume and timed off-host restore evidence is not met and is not
  claimed.
- **Architecture unchanged:** the five Modulith roots, the single approved
  `access -> audit::attempt-admission` edge, permissions, audit guarantees,
  tenancy, manifest `0.1.0` and the packaged forbidden-library guard are
  unchanged by P4; no backend Java code or migration was added.

## 2. Prepared deployment assets

The hardened templates live under `deploy/` and are listed with their exact
contract in [deploy/README.md](../../deploy/README.md). They are examples and
must be installed only on a future dedicated host after every gate in §9 is
satisfied:

| Asset | Purpose | Validation performed (P4) |
|---|---|---|
| `deploy/nginx/authority-pro.conf.example` | TLS termination, HTTP to HTTPS redirect, static Angular bundle, `/api/` proxy to loopback, CSP placeholder, hidden/actuator/private-file denial | Assertions in `deploy-assets.test.mjs`; not parsed by nginx on any host |
| `deploy/systemd/authority-pro.service.example` | Hardened service template: dedicated user, `LoadCredential=`, read-only filesystem, no capabilities, memory-denied W^X | Assertions in `deploy-assets.test.mjs`; not installed or started |
| `deploy/systemd/authority-pro.env.example` | Non-secret environment coordinates only; no `AUTHORITY_PRO_MODE` | Assertions in `deploy-assets.test.mjs`; fail-closed assumption not rehearsed on a host |
| `deploy/postgres/postgresql-16-pitr.conf.example` | Dedicated PostgreSQL 16.16 WAL archiving and restore settings, loopback only | Assertions in `deploy-assets.test.mjs`; not applied to a production cluster |
| `deploy/postgres/pg_hba.conf.example` | Loopback-only role-specific `scram-sha-256` rules, explicit rejects | Assertions in `deploy-assets.test.mjs`; not applied to a production cluster |
| `deploy/postgres/bootstrap-roles.sql.example` | Role/template bootstrap matching the launcher verification contract, passwords supplied as psql variables | Assertions in `deploy-assets.test.mjs`; not executed anywhere |
| `deploy/postgres/wal-push.sh.example` | Fail-closed, checksum-sidecar, no-overwrite WAL archive command | POSIX `sh -n` syntax and content assertions; not installed in a production PostgreSQL cluster |
| `deploy/postgres/wal-fetch.sh.example` | Fail-closed restore command verifying the checksum sidecar and never overwriting | POSIX `sh -n` syntax and content assertions; used in the disposable PITR validation through a simplified in-container restore policy, not as a production script |
| `deploy/postgres/base-backup.sh.example` | `pg_basebackup` physical base backup with manifest checksums, atomic publication and no overwrite | POSIX `sh -n` syntax and content assertions; not executed |
| `deploy/postgres/wal-health.sql.example` | Read-only `pg_stat_archiver` and `.ready` segment health query with a 5 minute archive-age threshold | Content assertions; not run against a production cluster |
| `deploy/systemd/authority-pro-base-backup.service.example` and `.timer.example` | Prepared daily 02:00 UTC base backup units, not enabled | Assertions in `deploy-assets.test.mjs`; not installed or enabled |

All scripts carry `#!/bin/sh`, `set -eu` and `umask 077`, refuse symlinks and
existing final targets, and never embed passwords, passphrases, tokens or
private keys. The templates were not checked by `nginx -t`,
`systemd-analyze verify`, a target PostgreSQL server or a browser on a real
TLS listener; those checks remain deployment gates (§9).

## 3. Production HTTP profile and TLS reverse proxy

The application side of the production HTTP profile is implemented under
[ADR-0013](../adr/ADR-0013-production-http-profile.md)
(`authority-skeleton-production.properties`, `ProductionHttpProfileConfiguration`,
`ProductionHttpProfile.validate` and `SecurityHeadersFilter`):

- The `production` profile refuses to start without an HTTPS public URL, a
  configured proxy allow-list, a Secure cookie and a `__Host-` session name.
- Session cookie: `__Host-authority_pro_session` with `Secure`, `HttpOnly`,
  `SameSite=Lax`, `Path=/` and no `Domain`; CSRF cookie is `Secure`.
- HSTS is `max-age=15768000` without `includeSubDomains` or `preload`, emitted
  only when an allow-listed proxy declares HTTPS; forwarded headers from an
  unlisted peer are ignored.
- The response carries `X-Frame-Options: DENY`, `X-Content-Type-Options:
  nosniff`, `Referrer-Policy: no-referrer`, the restrictive
  `Permissions-Policy` and the document CSP with deploy-computed script hashes
  from `tools/csp-hashes.mjs`; Angular inline styles remain covered only by
  `style-src 'self' 'unsafe-inline'`.

The hardened nginx template adds the deployment side:

- HTTP port 80 redirects with `301` to HTTPS; TLS is `TLSv1.2 TLSv1.3`,
  session tickets disabled and server tokens off.
- Static assets are served from `/srv/authority-pro/frontend/browser`; `/api/`
  is proxied only to loopback `http://127.0.0.1:8080` with explicit `Host`,
  `X-Forwarded-For`, `X-Forwarded-Proto`, `X-Forwarded-Host`, `Forwarded ""`
  and `Connection ""` headers and bounded connect/read timeouts.
- `/actuator`, dotfiles, source maps, `.env`, `.sql` and `.log` paths return
  404; the CSP placeholder `sha256-REPLACE_WITH_BUILD_HASH` must be replaced
  from the exact built bundle before installing the configuration.

Open items, not claimed as done: the template has not been parsed by nginx, no
TLS certificate was issued, no reverse-proxy allow-list was exercised end to
end, and no browser loaded the bundle through nginx with the generated CSP.
Those are staging gates (§9) and stay outside P4 preparation.

## 4. Secret handling contract

No password, passphrase, token, private key or TLS key material belongs in
this repository, in an environment variable, in a command-line argument or in
an evidence file.

- **Systemd credentials:** `LoadCredential=` exposes each secret as a
  read-only file under `${CREDENTIALS_DIRECTORY}` (mode `0400`, owned by the
  service user). Source files under `/etc/authority-pro/secrets/` are
  root-owned, mode `0600`, on a root-only filesystem. The service template
  loads the runtime database credential; the backup template loads a
  `pgpass` credential file for the replication-capable backup role.
- **Environment file:** `authority-pro.env.example` carries only non-secret
  coordinates: public URL, trusted proxy allow-list, worker id, loopback
  database host/port and credential *paths*. It contains no password, secret,
  token or key value and leaves `AUTHORITY_PRO_MODE` unset. The launcher's
  existing override allow-list already refuses `SPRING_*`, `SERVER_*`,
  `MANAGEMENT_*`, `PG*`, `FLYWAY_*`, `JDBC_*`, `HIKARI_*`, `DATABASE_*`,
  `DB_*` and unknown `AUTHORITY_PRO_*` keys.
- **Database roles:** separate credentials per role (runtime, migrator,
  provisioner, backup), generated off-host and stored in the operator's
  secret store. Role bootstrap accepts passwords through psql variables
  (`:'runtime_verifier'` etc.) and never contains plaintext password literals.
- **TLS keys:** the private key stays root-owned mode `0600` at
  `/etc/authority-pro/tls/privkey.pem`; the nginx master process reads it
  before dropping privileges.
- **Backup passphrase:** follows the existing backup runbook — masked prompt,
  owner password manager and one sealed off-site escrow copy; never written
  to the server, repository, logs or evidence.
- **Production launcher contract:** a later approved increment implementing
  production launcher activation must read credentials only from absolute
  regular files (no symlinks, bounded UTF-8, no echoed values) referenced by
  configuration or credential directories. The local staging path implemented
  and tested on 2026-12-30 already follows this credential-file contract for
  the runtime database password and OIDC client secret
  (`AUTHORITY_PRO_MODE=staging` refuses environment secrets), but it is
  unqualified on staging and does not implement production activation. The
  local-only staging bootstrap modes and `tools/staging-bootstrap.mjs` were
  executed locally on the fixed `authority_pro_staging` database only on
  2026-12-30 (never `authority_pro`); no hosted staging database was
  provisioned or qualified. Remote CI run `52709552854` at `eb43e1b` passed
  all five jobs on 2026-12-30 for the committed local bootstrap snapshot
  (confirmed with `gh run watch --exit-status`), and the packaged staging
  launcher was smoke-tested locally against fixed `authority_pro_staging` on
  2026-12-30 (liveness 200, readiness 503 expected, OIDC disabled,
  HSTS/Secure cookie headers, no hosted contact). The existing local modes keep
  their bounded-stdin secret path and main-database guard.
- **Rotation:** replace the credential file or source secret, then restart
  only the consuming service; never rotate by writing secrets into a unit
  file, environment file, command line or log. No secret was generated or
  rotated in P4.

## 5. Production PostgreSQL topology template

`deploy/postgres/bootstrap-roles.sql.example` encodes the same role and
privilege contract already enforced by the launcher verification
(`LocalDatabase`) for a future dedicated cluster: an `authority_pro_owner`
role with `NOLOGIN`, least-privilege login roles (`runtime` `CONNECTION LIMIT
5`, `migrator` limit `2`, `provisioner` limit `1`, `backup` with `REPLICATION`
limit `2`), `scram-sha-256` authentication, public revoked from database and
schema, owner/revoke/default-privilege setup and loopback-only `pg_hba`.
`postgresql-16-pitr.conf.example` pins the PostgreSQL 16.16-compatible
settings for a dedicated cluster: loopback listener, `wal_level=replica`,
`archive_mode=on`, `archive_command=/usr/local/lib/authority-pro/wal-push.sh
%p %f`, `archive_timeout=60s`, `max_wal_senders=3`,
`wal_compression=zstd`, `password_encryption=scram-sha-256`, and a commented
`restore_command` using `wal-fetch.sh`. Nothing in this section was applied
to the shared cluster, `authority-pro-postgres` or any existing database.

## 6. Standard/PITR design

### 6.1 Objectives and failure model

[ADR-0016](../adr/ADR-0016-backup-recovery-targets.md) sets Standard at RPO
15 min, RTO 1 h and 99.5% monthly availability, conditional on a WAL/PITR
design and hosting topology; hosting topology is still undecided, so Standard
stays inactive and no objective is claimed as met. The design covers:

- loss or corruption of the primary PostgreSQL data volume;
- accidental destructive writes that must be undone to a point before the
  incident;
- loss of the primary host while the protected archive and base backups
  survive off-host; 
- archive failure or missing/corrupt WAL between a base backup and a recovery
  target (the restore must fail closed rather than promote on incomplete
  history).

It does not cover site loss without an off-host copy, simultaneous loss of
encryption keys, tenant-selective restore, or host-loss acceptance (H09
deferred).

### 6.2 Cadence, retention and protection

- **WAL archiving:** continuous WAL archive on the dedicated PostgreSQL 16.16
  cluster with `archive_mode=on`, `wal_level=replica` and `archive_timeout=60s`
  so an idle server still closes and archives a segment within one minute.
  `wal-push.sh` validates the WAL name, writes a SHA-256 sidecar, and uses
  atomic no-overwrite publication so an archive segment is never silently
  replaced.
- **Base backup:** one physical base backup per day at 02:00 UTC (prepared
  timer, `Persistent=true`, randomized delay up to 5 minutes) through
  `pg_basebackup -Fp -X stream --checkpoint=fast --manifest-checksums=SHA256
  --no-password`, with manifest verification, `umask 077`, atomic publication
  and no overwrite of an existing timestamped directory. The prepared units
  are templates and are not enabled.
- **Retention:** daily base backups kept 14 days; WAL archive kept at least 15
  days so every retained base has its full WAL history plus a one-day margin.
  Pruning must never delete the WAL required by a retained base backup; prune
  only after a newer base backup has been verified and only by an operator or
  approved job on the archive target.
- **Protection and off-host:** the production base-backup directory and WAL
  archive must live on a protected, encrypted volume that is replicated or
  transferred off-host with verified transfer receipts; the archive must be
  append-only/no-overwrite from PostgreSQL's viewpoint and readable only by
  the backup/restore roles and operator. Encryption at rest and off-host
  replication are hosting obligations, not delivered by the templates; no
  encryption key or destination was created in P4.

### 6.3 Planned RTO path

1. Detect the incident and stop writes; record the incident time and choose a
   recovery target time or LSN before the unwanted change.
2. Provision or access a clean replacement host with the same pinned
   PostgreSQL 16.16 image, a verified base backup and the protected archive.
3. Restore the base backup, verify `backup_manifest` and `PG_VERSION`, then
   configure `recovery.signal`, `restore_command` (`wal-fetch.sh %f %p`),
   `recovery_target_time` or `recovery_target_lsn` and
   `recovery_target_action='promote'` with inclusive target semantics.
4. Start PostgreSQL in recovery, wait for promotion, verify the expected
   marker/data state, migration history and constraints, then start the
   application with the production profile behind the hardened nginx
   template and verify login, denied paths and health endpoints.
5. Keep the failed primary isolated until evidence is collected; rotate
   credentials and reopen service only after verification.

The RTO clock includes detection, host provisioning, transfer, restore and
application verification. No timed real-volume restore has run; the 1 h target
is not proven.

### 6.4 Monitoring and alerting

`wal-health.sql.example` reports `pg_stat_archiver` state, archive age and
failing/ready segments; the intended alert budget is archive latency above
5 minutes, any new `last_failed_time` after `last_archived_time`, or no
archived WAL. The daily base backup timer must alert on a missing or failed
run and on missing/invalid manifest checksums. No production monitoring
target, alert route or on-call procedure exists yet (unprepared host), so this
is a design requirement for the deployment gates, not a live control.

## 7. Prepared restore and verification procedure

The disposable validation proves the mechanics; a real restore remains an
operator procedure on a clean isolated host:

1. Identify the newest verified base backup safely older than the incident,
   confirm its manifest checksum and that WAL segments up to the target are
   archived with valid sidecars. Never proceed with a gap or a corrupt segment.
2. Copy the base into an empty data directory owned by PostgreSQL, add
   `recovery.signal` and the `restore_command`/recovery target settings; keep
   the archive read-only.
3. Start PostgreSQL, wait for promotion, and verify: `pg_is_in_recovery()` is
   false, application markers match the expected target set, Flyway migration
   history and checksums match the backup, and catalog/table checks succeed.
4. Start the application only with the production profile and credential
   files; check the session cookie, HSTS/CSP headers, denied `/actuator` and
   dotfile paths, a golden login path and a denied path.
5. Record timings, recovery target, base backup age, WAL age, markers and
   evidence location with `acceptanceEvidence` kept false for synthetic runs.
   Any missing/corrupt WAL abort must never be bypassed by promotion.

## 8. Disposable PITR validation (performed)

`tools/pitr-validation.mjs` (`npm run pitr:validate`) validates the design on
disposable containers only:

- It uses the pinned PostgreSQL 16.16 image
  `postgres@sha256:e7642ac3e515e24afb33f63eb6a21f3326e4c0ae6110129f5ef206ee48502c93`
  with `--network none`, `--memory 256m`, `--memory-swap 256m`, `--cpus 0.5`,
  `--pids-limit 128` and unique `authority-pro-pitr-<role>-<runId>` names
  labelled `com.authoritypro.pitr-validation`.
- It starts an ephemeral primary with `wal_level=replica`,
  `archive_mode=on`, `archive_timeout=1s` and a fail-closed, no-overwrite
  `archive_command`, writes markers `A`, `B`, `C`, takes a base backup with
  manifest checksums, and records a target LSN after `B` and a target time
  between `B` and `C`.
- It restores once to the LSN target and once to the time target with
  `recovery_target_action='promote'` and inclusive targets, asserting the
  restored marker set is exactly `A,B` both times (never `C`).
- It then restores with the `B`-period WAL segment removed and again with that
  segment corrupted, asserting that neither restore promotes; containers are
  stopped/removed and temporary files cleaned up best-effort.

Local execution on 2026-12-24 printed:

```
PITR_VALIDATION_OK
{"ok":true,"tool":"pitr-validation","image":"postgres@sha256:e7642ac3e515e24afb33f63eb6a21f3326e4c0ae6110129f5ef206ee48502c93","marker":"pitr-validation-b723f5164cb8e372","checks":{"archiveFiles":7,"baseBackupManifest":true,"lsnRestore":{"passed":true,"markers":"A,B"},"timeRestore":{"passed":true,"markers":"A,B"},"missingWalBlockedPromotion":true,"corruptWalBlockedPromotion":true},"targets":{"lsn":"0/5000170","time":"2026-12-24T19:21:45.559Z"}}
```

The `tools/pitr-validation.test.mjs` suite has 6 tests and
`tools/deploy-assets.test.mjs` has 9 tests (15 new tests total, root suite
428/428). The CI `migrations` job runs `node tools/pitr-validation.mjs` on a
disposable runner after the migration qualification; the workflow keeps its
five jobs. This validation is a disposable design check only: it is not a
production cluster, not a real-volume restore, not an off-host transfer, not a
timed RTO/RPO acceptance and not a substitute for H09.

## 9. Deployment gates and go/no-go checklist

No production deployment, installation or activation may proceed until every
gate below is satisfied and separately recorded. Any unchecked item is a
NO-GO; this P4 preparation satisfies none of the production activation gates
by itself.

| Gate | Requirement | State on 2026-12-30 |
|---|---|---|
| G1 — Owner reopening | ADR-0015 option B is explicitly reopened by a signed owner decision that satisfies all five X-01 preconditions (restore drill, Flyway validate/checksum audit, migration on a copy plus full security suite, timed rollback plan, signed approval) | NOT MET — option B in force; main database at V1; no reopening requested |
| G2 — Production launcher activation | A separately authorized increment implements and qualifies a production launcher/datasource path with the credential-file contract and fail-closed startup; current launcher has no production mode | NOT MET — production activation intentionally not implemented under ADR-0015 option B; a local staging precursor (`AUTHORITY_PRO_MODE=staging`) and local-only staging bootstrap were implemented and tested/executed locally only on 2026-12-30 (`authority_pro_staging` on loopback, never `authority_pro`), with local-only startup smoke of the packaged staging launcher against fixed `authority_pro_staging` executed on 2026-12-30 and remote Foundation runs `52695091948` at `ec3adce`, `52709552854` at `eb43e1b` and `52711031696` at `63b38a8` passed all five jobs on 2026-12-30, not staging-qualified; `AUTHORITY_PRO_MODE=production` still fails closed with `MODE_INVALID` |
| G3 — Hosted staging rehearsal | Install templates on a disposable staging host (not the production host); run `nginx -t`, certificate/TLS check, proxy-trust check, production-profile cookie/HSTS/CSP browser check, systemd unit verification, and generated CSP hash replacement | NOT MET — templates assert-tested only; no nginx, systemd, TLS or browser rehearsal |
| G4 — Secret provisioning and rotation | Generate distinct secrets off-host, install root-owned `0600` source files and `LoadCredential` units, prove least-privilege roles and rotation; confirm no secret enters repo, env, argv, logs or evidence | NOT MET — contract prepared; no secret generated or installed |
| G5 — PostgreSQL PITR target | Provision the dedicated PostgreSQL 16.16 cluster, install `wal-push.sh`/`wal-fetch.sh` and `wal-health.sql`, enable archiving and the base-backup timer, verify archive health and off-host transfer receipts on a disposable target | NOT MET — design and disposable validation only |
| G6 — Timed isolated restore | Execute a timed restore from the protected off-host archive into a clean isolated target, verify markers, schema/migration integrity and application golden/denied paths, and record actual lost-window and duration against 15 min/1 h | NOT MET — no real-volume or off-host timed restore; real-volume acceptance withheld |
| G7 — Monitoring and operations | Wire archive-lag (>5 min), archive-failure and base-backup-failure alerts to an owned channel; record retention/pruning, rollback, incident and key-rotation procedures and on-call ownership | NOT MET — SQL template only |
| G8 — Host-loss recovery (H09) | Complete or explicitly owner-waive the deferred off-site host-loss drill and production signing-key decision before any production opening | DEFERRED — H09 excluded; gate still carries the drill |

Stop conditions during any later rehearsal: stop immediately on any secret in
output or repository, any contact with the main database at V1 outside a
separately approved reopening, any promotion from missing/corrupt WAL, any
failed `nginx -t`/TLS/browser check, or any divergence from the recorded
policy. Roll back the staging change and record the failure; never weaken a
guard to pass a gate.

## 10. Explicit limits of P4

- No deployment, installation, production activation, container creation
  outside the disposable PITR tool, or host modification occurred.
- No production nginx/systemd/PostgreSQL configuration was parsed or started;
  no TLS certificate or key exists.
- No production base backup, WAL stream or archive health check exists; the
  backup scripts and units are templates only.
- Standard/PITR is validated only on small disposable containers; RPO/RTO
  targets are not proven and real-volume acceptance is withheld.
- H09 remains excluded and deferred; the main database remains at V1; the
  dedicated `authority-pro-postgres` container and other project containers
  were not touched.
- P5 was not started at P4 completion; it is now recorded separately in the
  [Level D exit evidence and release record](04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md), without deployment or production release.

## Related documents

- [ADR-0006 decision record — P1–P4 records](02-ADR-0006-DECISION-RECORD.md)
- [ADR-0013 — Production HTTP profile](../adr/ADR-0013-production-http-profile.md)
- [ADR-0015 — Main database level](../adr/ADR-0015-main-database-level.md)
- [ADR-0016 — Backup and recovery targets](../adr/ADR-0016-backup-recovery-targets.md)
- [X-01 revisit brief](../15-FOUNDATION-9.5/X-01-REVISIT-BRIEF.md)
- [Backup and restore runbook](../15-FOUNDATION-9.5/phase-8/00-BACKUP-RESTORE-RUNBOOK.md)
- [Off-site timed drill plan](../15-FOUNDATION-9.5/phase-8/01-OFFSITE-DRILL-PLAN.md)
- [Production deployment assets](../../deploy/README.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
