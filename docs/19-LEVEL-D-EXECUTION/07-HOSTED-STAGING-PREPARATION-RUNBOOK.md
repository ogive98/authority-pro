# Hosted staging pre-purchase preparation runbook — prepared, not executed

**Decision status:** PREPARATION ONLY — no owner decision is recorded here. Gate
S0 stays NOT MET until a dated owner decision completes every field of the
[S0 owner decision dossier](06-STAGING-S0-OWNER-DECISION-BRIEF.md). Nothing in
this runbook authorizes a purchase, a host, DNS, TLS, a secret, a key, an OIDC
client, a database, a container or a production action.

**Delivery status:** Prepared on 2026-12-31 under the owner instruction "on vas
essayer de tt faire ( possible ) avant tt acheter" (do everything possible
before buying the domain and staging VPS). No purchase, host, DNS record, TLS
certificate, Control Center OIDC client, secret, key, backup, database or
container was created, installed, started, rotated or contacted for it. No
staging or production system was contacted, no secret was generated, and no
production asset was changed. Production deployment remains NOT APPROVED,
[ADR-0015](../adr/ADR-0015-main-database-level.md) option B stays in force
(`authority_pro` stays at V1, `authority_cc` stays untouched), hosted staging
execution stays NOT EXECUTED, gates S0–S5 and hardening gate G2 stay NOT MET,
and `AUTHORITY_PRO_MODE=production` still fails closed with `MODE_INVALID`.
Commit `3e49b21` (including `0fe8f53`) was pushed to `origin main` on
2026-12-31 and Foundation run `52905784430` at `3e49b21` passed all five jobs on
2026-12-31 (confirmed with `gh run watch --exit-status`; remote documentation
reports 0 errors with 137 documents, 1872 links, 12 diagrams and 442/442
tooling tests, remote backend reports 642 unit, architecture and contract tests
and 8 packaged integration tests, and remote security passed); this remote run
validates the committed preparation snapshot only and neither deploys nor
executes staging or changes any gate. Evidence commit `68a496d` (documentation
only, adding this paragraph) was pushed to `origin main` on 2026-12-31 and its
Foundation run `52906190135` at `68a496d` also passed all five jobs on
2026-12-31 (confirmed with `gh run watch --exit-status`); it changes
documentation only and alters no code, asset, gate or execution status.
On 2026-12-31, under a separate explicit owner go ("go"), the hosted staging
database bootstrap/verification procedure template and its staging-only
`pg_hba` template were prepared under `deploy/staging/` and tested locally with
fake tools only (8 new tool tests, root suite 452/452, `npm run check:docs`
0 errors); no database, container, host, secret or staging/production system
was contacted or executed, the S1 hosted-staging DB procedure is now covered
by a prepared template only, and staging qualification remains NOT MET.
Commit `d00f61a` (hosted staging DB bootstrap procedure, `pg_hba` template,
fake-tool tests and documentation only) was pushed to `origin main` on
2026-12-31 and Foundation run `52912010788` at `d00f61a` passed all five jobs
on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote documentation
reports 0 errors with 137 documents, 1875 links, 12 diagrams and 452/452
tooling tests, remote backend reports 643 unit, architecture and contract
tests and 8 packaged integration tests, remote frontend reports 174 tests
across 23 files, and remote security and migrations passed). This remote run
validates the committed preparation snapshot only and neither executes the
procedure nor qualifies S1 or changes any gate.
On 2026-12-31, under a separate explicit owner go ("go pour le modèle de
provisioning d'hôte (PostgreSQL 16, TLS/reverse proxy, systemd) vérifié
statiquement, non exécuté"), the host provisioning model
`deploy/staging/provision-staging-host.sh.example`,
`deploy/staging/nginx-authority-pro-staging.conf.example` and
`deploy/staging/postgresql-staging.conf.example` was prepared and statically
tested only (4 new tool tests, root suite 456/456, `npm run check:docs` 0
errors); no host, package, systemd unit, nginx site, PostgreSQL cluster, TLS
certificate, secret or service was installed, started or executed, and S3
remains NOT MET. Commit `b5561a3` was pushed to `origin main` on 2026-12-31 and
Foundation run `52917972103` at `b5561a3` passed all five jobs on 2026-12-31
(confirmed with `gh run watch --exit-status`); this remote run validates the
static provisioning templates and documentation only and neither runs the
provisioning script nor changes any gate.

**Execution status:** NOT EXECUTED — this runbook lists what can be prepared
before purchase and what remains blocked until the owner supplies the B1–B9
values and performs the last-minute purchase and provisioning.

## 1. Purpose and scope

The owner prefers to buy the domain and VPS at the last minute. All
preparation that does not require a live host, DNS, TLS or secret material is
done now; live setup and qualification stay gated.

| Area | Prepared before purchase | Blocked until purchase / owner go |
|---|---|---|
| Staging launcher configuration | Non-secret staging environment template and matching systemd unit template under `deploy/staging/` (placeholders only) | Replacing placeholders with B1/B3/B4 values; installing files on a host |
| Evidence hygiene | Secret-aware scan tool `npm run evidence:scan` with unit tests (reads one absolute, regular, non-symlink, bounded UTF-8 credential file; reports only `FOUND`/`NOT FOUND` plus file counts) | Owner-approved evidence directory and reviewer (B6), scanning real staging evidence |
| Host, DNS, TLS | Purchase prerequisites, firewall/DNS/TLS checklist in §2–§3, and a static-tested host provisioning template for PostgreSQL 16, TLS reverse proxy and systemd unit under `deploy/staging/` (§3, NOT EXECUTED) | Buying the domain/VPS, creating DNS records, issuing certificates, running provisioning, opening the host |
| Database | Prepared hosted staging DB bootstrap/verification procedure template `deploy/staging/bootstrap-authority-pro-staging.sh.example`, staging-only loopback `deploy/staging/pg_hba.conf.example` and fake-tool tests (§5); warning not to apply production PostgreSQL templates literally on staging | Executing `prepare`/`verify` on an approved staging host after the dated S0 decision (separate explicit go), creating any staging database, role, secret or backup |
| Control Center staging | Existing runbook contracts in [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §4.3 (sibling repository) | Deploying Control Center staging, creating staging database/roles, generating opaque secrets, registration of the OIDC client |
| Secrets, synthetic accounts, rotation, teardown | Contracts already recorded in the [S0 dossier](06-STAGING-S0-OWNER-DECISION-BRIEF.md) Part A | B4/B5/B7/B8 owner values, secret generation, synthetic account creation, drill and teardown execution |

**Preparation is not acceptance:** local tests, local templates and local tool
tests are not staging qualification evidence. No gate is closed here.

## 2. Last-minute purchase checklist (not executed)

These are the minimum purchases for the dedicated staging environment; they
are owner decisions B1/B2 and are not made by this document.

| Item | Minimum staging need | Notes |
|---|---|---|
| Domain | One domain (or one zone you control) with two subdomains: `cc.staging.<domain>` for Control Center and `app.staging.<domain>` for Authority Pro | The two origins must be distinct public HTTPS origins; `.example` placeholders in templates are reserved and must never be registered |
| Staging VPS | One dedicated staging VPS, not the production host, not shared with production databases or secret stores: 2 vCPU, 4 GB RAM, 40–80 GB SSD, Ubuntu 24.04 LTS or Debian 12 | PostgreSQL 16 runs on loopback of this host under the current launcher contract (`AUTHORITY_PRO_DB_HOST=127.0.0.1`); a remote database would need a separate authorized S1 increment |
| DNS | An `A` record (and `AAAA` only if IPv6 is configured on the host) for both subdomains, short TTL for the first setup | Confirm record ownership in B1; DNS changes happen only after the dated S0 decision |
| TLS | Certificates for both subdomains from the chosen CA/ACME source (for example Let's Encrypt), TLS 1.2/1.3 only, private key root-owned `0600` at the deploy convention path | HTTP port 80 redirects to HTTPS with `301`; renewal owner and mechanism are B2 |
| Network | Inbound `22/tcp` restricted to the owner's administration address, inbound `80/tcp` and `443/tcp` public; no inbound `5432/tcp` or `8080/tcp` | PostgreSQL and both backend applications stay on loopback behind the TLS reverse proxy |
| Time | NTP-synchronized host clock; record the observed UTC offset before the run | Required by the OIDC staging runbook pre-flight |

## 3. Prepared staging assets and future host layout (not installed)

No staging file was installed or parsed by a live service. Production templates
under `deploy/` remain unchanged; the new staging assets are additive and
staging-only:

- [deploy/staging/authority-pro-staging.env.example](../../deploy/staging/authority-pro-staging.env.example):
  non-secret staging coordinates only. It sets `AUTHORITY_PRO_MODE=staging`,
  `AUTHORITY_PRO_DB_HOST=127.0.0.1`, explicit `AUTHORITY_PRO_DB_PORT`, the
  runtime credential file path, HTTPS public URL, exact trusted-proxy
  allow-list, worker ID, and the eight all-or-none `AUTHORITY_PRO_OIDC_*` keys
  with `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` (no environment secret). It
  omits migrator/provisioner file keys on purpose: the staging launcher
  allow-list accepts only the keys listed in the template and refuses unknown
  `AUTHORITY_PRO_*` keys or environment secrets (`ENVIRONMENT_OVERRIDE_FORBIDDEN`,
  `SECRET_ENVIRONMENT_FORBIDDEN`).
- [deploy/staging/authority-pro-staging.service.example](../../deploy/staging/authority-pro-staging.service.example):
  hardened systemd unit template with `LoadCredential=runtime-password` and
  `LoadCredential=oidc-client-secret`, pointing at
  `/etc/authority-pro/secrets/staging/` sources (root-owned `0600`; read-only
  `0400` credential files to the service user), the same privilege hardening as
  the production template, and no environment secrets.
- [deploy/staging/bootstrap-authority-pro-staging.sh.example](../../deploy/staging/bootstrap-authority-pro-staging.sh.example):
  prepared POSIX shell template for `prepare` and `verify` of the fixed
  `authority_pro_staging` database on a dedicated staging host (§5). It is a
  template only, tested with fake tools only and NOT EXECUTED on any host,
  database or container.
- [deploy/staging/pg_hba.conf.example](../../deploy/staging/pg_hba.conf.example):
  prepared loopback-only SCRAM-SHA-256 `pg_hba` template for the dedicated
  staging PostgreSQL 16 cluster. It targets only `authority_pro_staging`, has
  no `trust` rule and must never be installed before the dated S0 decision.
- [deploy/staging/provision-staging-host.sh.example](../../deploy/staging/provision-staging-host.sh.example):
  prepared host provisioning template for the dedicated staging host
  (PostgreSQL 16, TLS reverse proxy, systemd unit). It requires root, accepts
  only the non-secret `--app-host`, `--csp-hash` and `--db-port` arguments,
  refuses placeholders, installs packages/configs/unit, checks TLS and runtime
  prerequisites, never creates secrets, never installs production PostgreSQL
  templates and never enables or starts `authority-pro-staging`. It is
  static-tested only (POSIX shell syntax and content assertions), NOT EXECUTED
  on any host.
- [deploy/staging/nginx-authority-pro-staging.conf.example](../../deploy/staging/nginx-authority-pro-staging.conf.example):
  prepared staging-only TLS reverse proxy template (HTTP-to-HTTPS 301, TLS
  1.2/1.3, HSTS and security headers, CSP build-hash placeholder, `/actuator`
  and private-path denial, `/api/` proxy to `127.0.0.1:8080`). It is rendered
  by the provisioning template and NOT INSTALLED.
- [deploy/staging/postgresql-staging.conf.example](../../deploy/staging/postgresql-staging.conf.example):
  prepared loopback-only PostgreSQL 16 settings template for
  `authority_pro_staging` (`listen_addresses = '127.0.0.1'`,
  `scram-sha-256`, no production database, no external listener). It is NOT
  INSTALLED.
- Existing [nginx template](../../deploy/nginx/authority-pro.conf.example)
  remains the unchanged production template and is not used for the staging
  host; staging uses the dedicated staging proxy template above.
- [tools/staging-evidence-scan.mjs](../../tools/staging-evidence-scan.mjs) and
  its tests: evidence secret scan (§4).

### Host provisioning model — prepared, statically verified, NOT EXECUTED

`deploy/staging/provision-staging-host.sh.example` wires the staging assets
for a future dedicated host after the dated S0 decision and a separate explicit
owner go:

```
sh deploy/staging/provision-staging-host.sh.example \
  --app-host <B1 app FQDN> \
  --csp-hash <sha256-base64-from-tools-csp-hashes> \
  --db-port <1-65535>
```

- Required before running: Ubuntu 24.04 LTS or Debian 12 with PostgreSQL 16
  packages available; packaged runtime JAR at
  `/opt/authority-pro/backend/authority-pro.jar` with executable Java under
  `/opt/authority-pro/runtime/bin/java`; frontend bundle at
  `/srv/authority-pro/frontend/browser/index.html`; installed staging env file
  at `/etc/authority-pro/authority-pro-staging.env` with B1/B3/B4 values and
  no `.example` placeholder or inline secret; TLS certificate/key at
  `/etc/authority-pro/tls/fullchain.pem` and root-owned mode `0600`
  `/etc/authority-pro/tls/privkey.pem`.
- The template validates the FQDN, CSP hash shape, port and prerequisite files,
  renders the staging nginx site and PostgreSQL port, installs the loopback
  PostgreSQL config, staging `pg_hba` and systemd unit, validates `nginx -t`,
  reloads systemd, and enables/restarts only PostgreSQL and nginx. It never
  creates credentials, never touches production PostgreSQL templates, and
  never enables or starts `authority-pro-staging`.
- `tools/staging-host-provisioning.test.mjs` adds 4 static tests: POSIX
  `sh -n` and shell guardrails, staging proxy TLS/loopback policy, PostgreSQL
  loopback/SCRAM policy, and template wiring/documentation. No host, package,
  systemd, nginx, PostgreSQL, certificate or service action was executed.


Future layout on the dedicated staging host once S0 is signed and the VPS
exists (not executed):

| Path | Purpose |
|---|---|
| `/etc/authority-pro/authority-pro-staging.env` | Installed from the staging env template with B1/B3/B4 values; mode `0640 root:authority-pro` |
| `/etc/authority-pro/authority-pro-staging.service` | Installed from the staging unit template and enabled only after the staging DB procedure |
| `/etc/authority-pro/secrets/staging/runtime-password` | Runtime DB role secret, root-owned `0600`, exposed by systemd `LoadCredential`; never echoed |
| `/etc/authority-pro/secrets/staging/oidc-client-secret` | OIDC client secret captured after staging client registration; not created before S0/S4 authorization |
| `/etc/authority-pro/secrets/staging/migrator-password`, `provisioner-password`, `backup-password` | Separate per-role database secrets for the staging DB bootstrap/backup roles, root-owned `0600`, read only by the root-run bootstrap procedure; never consumed by the launcher and never created before S0 authorization |
| `/etc/authority-pro/tls/privkey.pem` and certificate | Root-owned `0600` TLS private key and certificate at the deploy convention path |
| `/etc/nginx/sites-available/authority-pro-staging.conf` | Staging TLS reverse proxy site rendered from the staging template and linked into `sites-enabled` only by the provisioning template after S0 |
| `/etc/postgresql/16/main/conf.d/authority-pro-staging.conf` | Loopback-only PostgreSQL 16 settings installed from the staging template |
| `/etc/postgresql/16/main/pg_hba.conf` | Installed from `deploy/staging/pg_hba.conf.example`, loopback SCRAM rules only |
| `/etc/systemd/system/authority-pro-staging.service` | Installed from the staging unit template; never enabled or started by the provisioning template |
| `/var/log/authority-pro` | Application logs (non-secret; no credential material in logs) |

Pre-registration smoke variant: the staging launcher requires the eight OIDC
keys all-or-none. For a future first startup smoke with OIDC intentionally
disabled, comment out all eight `AUTHORITY_PRO_OIDC_*` lines and omit the
`LoadCredential=oidc-client-secret` line until client registration; this
variant has not been run on a hosted host and is not qualification evidence.

## 4. Evidence hygiene workflow (prepared tool, not run on staging evidence)

The staging runbook requires a secret-aware scan that reads the secret from
its protected source and reports only `FOUND`/`NOT FOUND` without echoing the
value (runbook §6.4). The prepared tool implements that for local or transient
evidence directories:

```
npm run evidence:scan -- --secret-file <absolute-credential-file> --target <file-or-directory> [--target ...]
```

- The credential file must follow the launcher credential-file contract:
  absolute path, regular file, not a symbolic link, 1–4096 bytes, optional
  single trailing LF/CRLF, no NUL/CR/LF inside, strict UTF-8, non-empty.
- Targets are regular files or directories scanned recursively; symbolic links
  inside directories are skipped and counted, and a symbolic link or missing
  target is refused. Search is byte-exact over the stripped credential bytes.
- Output is one aggregate line such as
  `STAGING_SECRET_SCAN RESULT=NOT_FOUND scanned_files=4 skipped_files=0`; the
  secret value and credential path are never printed.
- Exit codes: `0` = `NOT_FOUND`, `1` = `FOUND`, `2` = refused input with a
  code-only message (`STAGING_SECRET_SCAN_REFUSED STAGING_SCAN_*`).
- `FOUND` is a stop condition: do not archive or commit the evidence, follow
  the staging runbook §8 stop and credential-rotation rules, and record only
  the aggregate result. `NOT_FOUND` does not replace the named owner review
  and redaction required by B6 and runbook §6.4.

The tool's unit tests use synthetic values in OS temporary directories only;
they do not create, read or scan real secrets.

## 5. Hosted staging database bootstrap procedure — prepared and locally/CI tested, NOT EXECUTED

The only executed and verified database bootstrap remains the local-only tool
`npm run staging:bootstrap` / `npm run staging:verify`
([tools/staging-bootstrap.mjs](../../tools/staging-bootstrap.mjs)), which
targets the fixed local container `authority-pro-postgres` on
`127.0.0.1:5434` and the fixed database `authority_pro_staging` with local
DPAPI-verified operator credentials. It is not a hosted staging procedure and
must not be repointed at a staging host.

The packaged launcher's `migrate-staging-local` / `verify-staging-local` modes
(loopback host, explicit port, stdin secret, fixed `authority_pro_staging`) were
implemented and tested locally on 2026-12-30. They remain local-only
implementation and tests; they are reused by the prepared hosted template but
are not themselves qualified as a hosted staging procedure.

On 2026-12-31, under the separate owner go "go", the hosted staging DB
bootstrap/verification procedure template was prepared and tested locally with
fake tools only:

- `deploy/staging/bootstrap-authority-pro-staging.sh.example` (POSIX `sh`,
  shell syntax checked) exposes two commands:
  - `prepare --port <1-65535> --runtime-file <abs> --migrator-file <abs> \
    --provisioner-file <abs> --backup-file <abs> --java <abs> --jar <abs> \
    --receipt <abs>`
  - `verify --port <1-65535> --runtime-file <abs> --java <abs> --jar <abs> \
    --receipt <abs>`
- It requires root execution and local PostgreSQL admin access through
  `runuser -u postgres -- psql` peer authentication (no admin password file),
  clears inherited `PG*` variables, and refuses code-only with
  `STAGING_HOSTED_BOOTSTRAP_REFUSED <CODE>` (exit 2, never echoing secrets or
  paths). `verify` refuses migrator/provisioner/backup arguments.
- It validates the Java executable, the packaged JAR and its SHA-256 receipt
  (absolute regular non-symlink files; drift refuses before any database call),
  and reads the four separate role secrets from absolute regular non-symlink
  credential files under the launcher's bounded UTF-8 single-line contract
  (1–4096 bytes total, payload at most 256 bytes, optional trailing LF/CRLF, no
  NUL/CR/LF inside). Secret values are passed only over stdin to the local
  `psql` role setup and to the packaged migration/verification modes, never in
  argv, environment, logs, output or repository files. The local stdin
  `ALTER ROLE ... PASSWORD` statement runs under `scram-sha-256` with
  `standard_conforming_strings = on`; it is not persisted.
- Preflight asserts the server is PostgreSQL 16 (160000–169999), uses
  `password_encryption = 'scram-sha-256'`, refuses any `authority_pro`
  database, refuses `pg_hba_file_rules` errors or `trust` rules, and refuses
  any `pg_hba` rule naming `authority_pro`. `deploy/staging/pg_hba.conf.example`
  provides the matching loopback-only template: `local all postgres peer`,
  reject other local, SCRAM-SHA-256 rules only for `authority_pro_staging` with
  `authority_pro_migrator`, `authority_pro_runtime` and
  `authority_pro_provisioner`, replication for `authority_pro_backup`, and
  reject for all other loopback connections; no `trust` rule and no
  `authority_pro` database rule.
- `prepare` verifies or creates the five least-privilege roles
  (`authority_pro_owner`, `authority_pro_migrator`, `authority_pro_runtime`,
  `authority_pro_provisioner`, `authority_pro_backup`) with the exact
  attributes, connection limits (5/2/1/2), migrator single `authority_pro_owner`
  membership (`INHERIT FALSE, SET TRUE`, no admin option) and no other
  memberships; refuses an existing `authority_pro_staging` database unless it
  is owned by `authority_pro_owner` and marked
  `authority-pro-staging-hosted`; creates it only when absent
  (`TEMPLATE template0 ALLOW_CONNECTIONS false CONNECTION LIMIT 8`), then
  hardens database PUBLIC/schema/default privileges and sets the marker,
  `CONNECTION LIMIT 8` and `ALLOW_CONNECTIONS true`.
- It then runs packaged Flyway V1–V14 through `migrate-staging-local` with the
  migrator credential, requires exactly one `MIGRATION_OK count=N` line,
  rechecks the target database, validates exactly fourteen sequential successful
  `SQL` history rows with non-null checksums, runs `verify-staging-local` with
  the runtime credential requiring exactly one `STAGING_DATABASE_OK`, and
  prints only `STAGING_HOSTED_BOOTSTRAP_OK target=authority_pro_staging port=...
  created=... migrations=... history=14 runtime_verified=true`. The
  `migrations` value is Flyway's executed count for that invocation (0 when the
  database is already at V14); `history=14` is the validated total history.
- `verify` performs read-only assertions on the roles, target marker, history
  and runtime role, then prints only `STAGING_HOSTED_VERIFY_OK
  target=authority_pro_staging port=... history=14 runtime_verified=true`.
- `tools/hosted-staging-bootstrap.test.mjs` adds 8 local tests using fake
  `id`, `runuser`, `psql` and `java` tools plus synthetic secrets in OS
  temporary directories only: argument/port/path validation, non-root and
  artifact-drift refusal, credential-file contract cases, `prepare` on absent
  and existing marked targets (including zero executed migrations), `verify`
  success and wrong-marker/incomplete-history refusals, secret-free output/env
  checks and `pg_hba`/shell-syntax assertions.

Limits: the procedure is NOT EXECUTED on any real PostgreSQL 16
cluster, host, container, staging or production system; it was exercised only
against fake tools and synthetic secrets in temporary directories. No root
host, `runuser`, real `psql` or packaged JAR was invoked. Local fake-tool
tests and CI validation are not staging qualification evidence: S1 remains
NOT MET for staging execution until a dated S0 decision, a separately
authorized execution on the dedicated staging host and recorded hosted
evidence exist. Executing the prepared procedure requires its own explicit
owner go and is not authorized by this runbook.

**Warning:** the production PostgreSQL templates under `deploy/postgres/`
hardcode the production database `authority_pro` and its role/grant contract
(`bootstrap-roles.sql.example`, `pg_hba.conf.example`). They must not be
applied literally on the staging host, where creating or pointing at
`authority_pro` is forbidden by ADR-0015 option B and the staging guardrails.

## 6. Remaining owner actions and status (unchanged)

1. Complete B1–B9 and the dated Part C block in the
   [S0 owner decision dossier](06-STAGING-S0-OWNER-DECISION-BRIEF.md); S0 stays
   NOT MET until then.
2. Buy the domain and dedicated staging VPS at the chosen last minute, then
   provision DNS/TLS and the host only after the dated S0 decision and the
   per-step explicit go.
3. After the dated S0 decision and host provisioning, authorize separately
   the execution of the prepared hosted staging DB bootstrap/verification
   procedure (§5); no database or container execution is authorized now.
4. Run the staging campaign from the
   [OIDC staging qualification runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md)
   §5–§8 with the evidence scan and B6 reviewer.

| Gate | State on 2026-12-31 |
|---|---|
| S0 — Staging authorization | NOT MET — dossier prepared, no dated owner decision |
| S1 — Authority Pro staging runtime path | NOT MET for staging execution — local implementation/tests and a prepared hosted staging DB bootstrap/verification template with fake-tool tests only; procedure NOT EXECUTED on any hosted staging host or database |
| S2 — OIDC client-secret delivery | NOT MET for staging execution — local implementation/tests only, no staging secret delivered |
| S3 — Dedicated staging topology | NOT MET — no host, DNS or certificate exists; only a provisioning template and static tests exist, NOT EXECUTED |
| S4 — Control Center staging production safety | NOT MET — no staging Control Center, database or secret exists |
| S5 — Evidence, teardown and secret custody approval | NOT MET — no custodian, store, evidence location or teardown acceptance recorded |
| G2 — Production launcher activation | NOT MET — `AUTHORITY_PRO_MODE=production` fails closed with `MODE_INVALID`; ADR-0015 option B in force |

## Explicit limits

- This runbook authorizes nothing and purchases nothing: no host, DNS, TLS,
  secret, key, OIDC client, database, container or production system is
  contacted, generated or changed by it.
- Preparation, fake-tool tests, static provisioning tests and the prepared
  hosted staging DB procedure template are not staging qualification evidence
  and no operational acceptance is claimed.
- Production remains NOT APPROVED, hardening gates G1–G8 remain
  NOT MET/DEFERRED, ADR-0015 option B stays in force, `authority_pro` stays
  at V1 and `authority_cc` stays untouched.

## Related documents

- [Staging S0 owner decision dossier — prepared, not signed](06-STAGING-S0-OWNER-DECISION-BRIEF.md)
- [OIDC staging qualification runbook — prepared, not executed](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md)
- [Production hardening runbook — prepared, not deployed](03-PRODUCTION-HARDENING-RUNBOOK.md)
- [ADR-0037 — Authority Control Center OIDC federation](../adr/ADR-0037-identity-oidc-federation.md)
- [ADR-0013 — Production HTTP profile](../adr/ADR-0013-production-http-profile.md)
- [ADR-0015 — Main database level](../adr/ADR-0015-main-database-level.md)
- [Production deployment assets — prepared, not deployed](../../deploy/README.md)
- [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
