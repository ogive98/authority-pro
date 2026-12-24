-- ADR-0006 spike V11 — disposable database authority_pro_ld_spike only, test scope only.
-- Never applied to the main database: the main migration location keeps V1-V10.
CREATE SCHEMA spike AUTHORIZATION authority_pro_owner;
REVOKE ALL ON SCHEMA spike FROM PUBLIC, authority_pro_runtime;
GRANT USAGE ON SCHEMA spike TO authority_pro_runtime;
ALTER DEFAULT PRIVILEGES FOR ROLE authority_pro_owner IN SCHEMA spike
    REVOKE ALL ON TABLES FROM PUBLIC, authority_pro_runtime;
ALTER DEFAULT PRIVILEGES FOR ROLE authority_pro_owner IN SCHEMA spike
    REVOKE ALL ON SEQUENCES FROM PUBLIC, authority_pro_runtime;

-- Technical scenario state and its same-transaction critical record.
CREATE TABLE spike.tenant_settings (
    tenant_id uuid NOT NULL,
    setting_key text NOT NULL,
    setting_value text NOT NULL,
    revision bigint NOT NULL CHECK (revision > 0),
    aggregate_sequence bigint NOT NULL CHECK (aggregate_sequence > 0),
    updated_by uuid NOT NULL,
    updated_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, setting_key)
);

CREATE TABLE spike.settings_history (
    tenant_id uuid NOT NULL,
    setting_key text NOT NULL,
    revision bigint NOT NULL,
    old_value text,
    new_value text NOT NULL,
    actor_id uuid NOT NULL,
    occurred_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, setting_key, revision)
);

-- Consumer-independent durable publication, option 2 (spike-owned mechanism).
CREATE TABLE spike.outbox_event (
    tenant_id uuid NOT NULL,
    event_id uuid NOT NULL,
    aggregate_type text NOT NULL,
    aggregate_id text NOT NULL,
    aggregate_sequence bigint NOT NULL CHECK (aggregate_sequence > 0),
    event_type text NOT NULL,
    event_version integer NOT NULL CHECK (event_version > 0),
    payload text NOT NULL,
    occurred_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, event_id),
    UNIQUE (tenant_id, aggregate_type, aggregate_id, aggregate_sequence)
);

-- Per-consumer delivery state: independent completion, lease fencing, backoff, parking.
CREATE TABLE spike.outbox_delivery (
    tenant_id uuid NOT NULL,
    consumer text NOT NULL,
    event_id uuid NOT NULL,
    status text NOT NULL CHECK (status IN ('PENDING', 'LEASED', 'PARKED', 'COMPLETED')),
    attempt_count integer NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    replay_count integer NOT NULL DEFAULT 0 CHECK (replay_count >= 0),
    next_attempt_at timestamptz NOT NULL,
    lease_owner text,
    lease_token uuid,
    lease_expires_at timestamptz,
    lease_claimed_at timestamptz,
    last_error_code text,
    parked_at timestamptz,
    completed_at timestamptz,
    created_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, consumer, event_id),
    FOREIGN KEY (tenant_id, event_id) REFERENCES spike.outbox_event (tenant_id, event_id),
    CONSTRAINT outbox_delivery_lease_state CHECK (
        (status = 'LEASED') = (lease_token IS NOT NULL AND lease_owner IS NOT NULL AND lease_expires_at IS NOT NULL)),
    CONSTRAINT outbox_delivery_parked_state CHECK ((status = 'PARKED') = (parked_at IS NOT NULL)),
    CONSTRAINT outbox_delivery_completed_state CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL))
);

CREATE INDEX outbox_delivery_due_idx
    ON spike.outbox_delivery (tenant_id, consumer, status, next_attempt_at);
CREATE INDEX outbox_delivery_stream_idx
    ON spike.outbox_delivery (tenant_id, consumer, status);

-- Consumer inbox and idempotent effects, shared by both options.
CREATE TABLE spike.inbox (
    tenant_id uuid NOT NULL,
    consumer text NOT NULL,
    event_id uuid NOT NULL,
    processed_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, consumer, event_id)
);

CREATE TABLE spike.consumer_effects (
    tenant_id uuid NOT NULL,
    consumer text NOT NULL,
    event_id uuid NOT NULL,
    aggregate_id text NOT NULL,
    aggregate_sequence bigint NOT NULL,
    effect_value text NOT NULL,
    applied_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, consumer, event_id)
);

-- Authorized replay history; payload and original event identity are retained.
CREATE TABLE spike.replay_audit (
    tenant_id uuid NOT NULL,
    consumer text NOT NULL,
    event_id uuid NOT NULL,
    actor_id uuid NOT NULL,
    prior_attempt_count integer NOT NULL,
    prior_replay_count integer NOT NULL,
    replayed_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, consumer, event_id, prior_replay_count)
);

-- Minimal control-plane scheduling metadata: no payload, no business column.
CREATE TABLE spike.work_schedule (
    tenant_id uuid PRIMARY KEY,
    next_due_at timestamptz NOT NULL
);

-- Owner-only snapshot tables for the restore simulation (never granted to runtime).
CREATE TABLE spike.snapshot_tenant_settings (LIKE spike.tenant_settings);
CREATE TABLE spike.snapshot_settings_history (LIKE spike.settings_history);
CREATE TABLE spike.snapshot_outbox_event (LIKE spike.outbox_event);
CREATE TABLE spike.snapshot_outbox_delivery (LIKE spike.outbox_delivery);
CREATE TABLE spike.snapshot_inbox (LIKE spike.inbox);
CREATE TABLE spike.snapshot_consumer_effects (LIKE spike.consumer_effects);
CREATE TABLE spike.snapshot_replay_audit (LIKE spike.replay_audit);
CREATE TABLE spike.snapshot_work_schedule (LIKE spike.work_schedule);

ALTER TABLE spike.tenant_settings OWNER TO authority_pro_owner;
ALTER TABLE spike.settings_history OWNER TO authority_pro_owner;
ALTER TABLE spike.outbox_event OWNER TO authority_pro_owner;
ALTER TABLE spike.outbox_delivery OWNER TO authority_pro_owner;
ALTER TABLE spike.inbox OWNER TO authority_pro_owner;
ALTER TABLE spike.consumer_effects OWNER TO authority_pro_owner;
ALTER TABLE spike.replay_audit OWNER TO authority_pro_owner;
ALTER TABLE spike.work_schedule OWNER TO authority_pro_owner;

ALTER TABLE spike.tenant_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE spike.tenant_settings FORCE ROW LEVEL SECURITY;
ALTER TABLE spike.settings_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE spike.settings_history FORCE ROW LEVEL SECURITY;
ALTER TABLE spike.outbox_event ENABLE ROW LEVEL SECURITY;
ALTER TABLE spike.outbox_event FORCE ROW LEVEL SECURITY;
ALTER TABLE spike.outbox_delivery ENABLE ROW LEVEL SECURITY;
ALTER TABLE spike.outbox_delivery FORCE ROW LEVEL SECURITY;
ALTER TABLE spike.inbox ENABLE ROW LEVEL SECURITY;
ALTER TABLE spike.inbox FORCE ROW LEVEL SECURITY;
ALTER TABLE spike.consumer_effects ENABLE ROW LEVEL SECURITY;
ALTER TABLE spike.consumer_effects FORCE ROW LEVEL SECURITY;
ALTER TABLE spike.replay_audit ENABLE ROW LEVEL SECURITY;
ALTER TABLE spike.replay_audit FORCE ROW LEVEL SECURITY;
ALTER TABLE spike.work_schedule ENABLE ROW LEVEL SECURITY;
ALTER TABLE spike.work_schedule FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_scope ON spike.tenant_settings
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON spike.settings_history
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON spike.outbox_event
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON spike.outbox_delivery
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON spike.inbox
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON spike.consumer_effects
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON spike.replay_audit
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

-- Scheduling metadata is readable without tenant context (tenant ids only) by the runtime
-- worker; writes stay tenant-scoped. Data tables never follow this relaxation.
CREATE POLICY tenant_scope ON spike.work_schedule
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);
CREATE POLICY scheduler_metadata_read ON spike.work_schedule
    FOR SELECT TO authority_pro_runtime
    USING (true);

REVOKE ALL ON ALL TABLES IN SCHEMA spike FROM PUBLIC, authority_pro_runtime;
GRANT SELECT, INSERT, UPDATE ON spike.tenant_settings TO authority_pro_runtime;
GRANT SELECT, INSERT ON spike.settings_history TO authority_pro_runtime;
GRANT SELECT, INSERT, DELETE ON spike.outbox_event TO authority_pro_runtime;
GRANT SELECT, INSERT, UPDATE, DELETE ON spike.outbox_delivery TO authority_pro_runtime;
GRANT SELECT, INSERT ON spike.inbox TO authority_pro_runtime;
GRANT SELECT, INSERT ON spike.consumer_effects TO authority_pro_runtime;
GRANT SELECT, INSERT ON spike.replay_audit TO authority_pro_runtime;
GRANT SELECT, INSERT, UPDATE ON spike.work_schedule TO authority_pro_runtime;
