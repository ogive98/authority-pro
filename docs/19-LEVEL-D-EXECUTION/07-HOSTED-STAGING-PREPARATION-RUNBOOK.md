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
| Host, DNS, TLS | Purchase prerequisites and firewall/DNS/TLS checklist in §2–§3 | Buying the domain/VPS, creating DNS records, issuing certificates, opening the host |
| Database | Documented gap and design inputs for a hosted staging DB bootstrap (§5); warning not to apply production PostgreSQL templates literally on staging | Implementing and qualifying the hosted staging migration/bootstrap increment (separate authorized go), creating any staging database |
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
- Existing [nginx template](../../deploy/nginx/authority-pro.conf.example) is
  reused for the staging origin after replacing the `authority.example`
  server name, certificate/key paths, bundle root and CSP `sha256-REPLACE_WITH_BUILD_HASH`
  placeholder with build-specific values.
- [tools/staging-evidence-scan.mjs](../../tools/staging-evidence-scan.mjs) and
  its tests: evidence secret scan (§4).

Future layout on the dedicated staging host once S0 is signed and the VPS
exists (not executed):

| Path | Purpose |
|---|---|
| `/etc/authority-pro/authority-pro-staging.env` | Installed from the staging env template with B1/B3/B4 values; mode `0640 root:authority-pro` |
| `/etc/authority-pro/authority-pro-staging.service` | Installed from the staging unit template and enabled only after the staging DB procedure |
| `/etc/authority-pro/secrets/staging/runtime-password` | Runtime DB role secret, root-owned `0600`, exposed by systemd `LoadCredential`; never echoed |
| `/etc/authority-pro/secrets/staging/oidc-client-secret` | OIDC client secret captured after staging client registration; not created before S0/S4 authorization |
| `/etc/authority-pro/tls/privkey.pem` and certificate | Root-owned `0600` TLS private key and certificate at the deploy convention path |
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

## 5. Known gap: hosted staging database bootstrap is not implemented

The only executed and verified database bootstrap is the local-only tool
`npm run staging:bootstrap` / `npm run staging:verify`
([tools/staging-bootstrap.mjs](../../tools/staging-bootstrap.mjs)), which
targets the fixed local container `authority-pro-postgres` on
`127.0.0.1:5434` and the fixed database `authority_pro_staging` with local
DPAPI-verified operator credentials. It is not a hosted staging procedure and
must not be repointed at a staging host.

The packaged launcher's `migrate-staging-local` / `verify-staging-local` modes
(loopback host, explicit port, stdin secret, fixed `authority_pro_staging`) are
also local-only implementation and tests; they are not qualified as a hosted
staging DB procedure. Therefore the named S1 gap **no hosted staging
migration/bootstrap procedure** remains open.

**Warning:** the production PostgreSQL templates under `deploy/postgres/`
hardcode the production database `authority_pro` and its role/grant contract
(`bootstrap-roles.sql.example`, `pg_hba.conf.example`). They must not be
applied literally on the staging host, where creating or pointing at
`authority_pro` is forbidden by ADR-0015 option B and the staging guardrails.

Design inputs already fixed for a future separate authorized increment (not
implemented here): fixed staging database `authority_pro_staging`; loopback
PostgreSQL with SCRAM-SHA-256 and no trust rule; least-privilege non-superuser
roles (runtime owning no tables, separate migrator/provisioner/backup roles,
no audit mutation grants for the Control Center staging database); server
certificate/ACL checks matching the launcher's runtime verification; no
plaintext passwords in SQL/argv/environment; marker and ownership rules
equivalent to the local bootstrap's safety checks; and a local qualification
plus remote CI run before any hosted use. Implementing and executing that
increment requires its own explicit owner go and is not authorized by this
runbook.

## 6. Remaining owner actions and status (unchanged)

1. Complete B1–B9 and the dated Part C block in the
   [S0 owner decision dossier](06-STAGING-S0-OWNER-DECISION-BRIEF.md); S0 stays
   NOT MET until then.
2. Buy the domain and dedicated staging VPS at the chosen last minute, then
   provision DNS/TLS and the host only after the dated S0 decision and the
   per-step explicit go.
3. Authorize and implement the hosted staging DB bootstrap increment (§5)
   separately if hosted staging is to proceed; no database or container
   execution is authorized now.
4. Run the staging campaign from the
   [OIDC staging qualification runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md)
   §5–§8 with the evidence scan and B6 reviewer.

| Gate | State on 2026-12-31 |
|---|---|
| S0 — Staging authorization | NOT MET — dossier prepared, no dated owner decision |
| S1 — Authority Pro staging runtime path | NOT MET for staging execution — local implementation/tests only, no hosted staging DB bootstrap/migration procedure |
| S2 — OIDC client-secret delivery | NOT MET for staging execution — local implementation/tests only, no staging secret delivered |
| S3 — Dedicated staging topology | NOT MET — no host, DNS or certificate exists |
| S4 — Control Center staging production safety | NOT MET — no staging Control Center, database or secret exists |
| S5 — Evidence, teardown and secret custody approval | NOT MET — no custodian, store, evidence location or teardown acceptance recorded |
| G2 — Production launcher activation | NOT MET — `AUTHORITY_PRO_MODE=production` fails closed with `MODE_INVALID`; ADR-0015 option B in force |

## Explicit limits

- This runbook authorizes nothing and purchases nothing: no host, DNS, TLS,
  secret, key, OIDC client, database, container or production system is
  contacted, generated or changed by it.
- Preparation and local tool tests are not staging qualification evidence and
  no operational acceptance is claimed.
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
