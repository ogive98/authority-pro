-- ADR-0006 option 2 runtime durable publication. Runtime owns publication state only;
-- business consumers own their local effects and deduplication receipts are receipt-only.
CREATE SCHEMA runtime AUTHORIZATION authority_pro_owner;
REVOKE ALL ON SCHEMA runtime FROM PUBLIC, authority_pro_runtime;
GRANT USAGE ON SCHEMA runtime TO authority_pro_runtime;

ALTER DEFAULT PRIVILEGES FOR ROLE authority_pro_owner IN SCHEMA runtime
    REVOKE ALL ON TABLES FROM PUBLIC, authority_pro_runtime;
ALTER DEFAULT PRIVILEGES FOR ROLE authority_pro_owner IN SCHEMA runtime
    REVOKE ALL ON SEQUENCES FROM PUBLIC, authority_pro_runtime;

-- Consumer-independent durable publication intent.
CREATE TABLE runtime.outbox_event (
    tenant_id uuid NOT NULL,
    event_id uuid NOT NULL,
    producer text NOT NULL CHECK (length(btrim(producer)) > 0 AND length(producer) <= 96),
    event_type text NOT NULL CHECK (length(btrim(event_type)) > 0 AND length(event_type) <= 128),
    event_version integer NOT NULL CHECK (event_version > 0),
    aggregate_type text NOT NULL CHECK (length(btrim(aggregate_type)) > 0 AND length(aggregate_type) <= 64),
    aggregate_id text NOT NULL CHECK (length(btrim(aggregate_id)) > 0 AND length(aggregate_id) <= 128),
    aggregate_sequence bigint NOT NULL CHECK (aggregate_sequence > 0),
    payload text NOT NULL CHECK (octet_length(payload) BETWEEN 1 AND 65536 AND position(chr(0) in payload) = 0),
    occurred_at timestamptz NOT NULL,
    correlation_id uuid NOT NULL,
    causation_id uuid,
    created_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, event_id),
    CONSTRAINT outbox_event_aggregate_sequence
        UNIQUE (tenant_id, aggregate_type, aggregate_id, aggregate_sequence)
);

-- Per-consumer delivery state: independent completion, lease fencing, backoff and parking.
CREATE TABLE runtime.outbox_delivery (
    tenant_id uuid NOT NULL,
    consumer text NOT NULL CHECK (length(btrim(consumer)) > 0 AND length(consumer) <= 96),
    event_id uuid NOT NULL,
    status text NOT NULL CHECK (status IN ('PENDING', 'LEASED', 'PARKED', 'COMPLETED')),
    attempt_count integer NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    replay_count integer NOT NULL DEFAULT 0 CHECK (replay_count >= 0),
    next_attempt_at timestamptz NOT NULL,
    lease_owner text CHECK (lease_owner IS NULL OR (length(btrim(lease_owner)) > 0 AND length(lease_owner) <= 128)),
    lease_token uuid,
    lease_expires_at timestamptz,
    lease_claimed_at timestamptz,
    last_error_code text CHECK (last_error_code IS NULL OR last_error_code ~ '^[A-Z0-9_]{1,64}$'),
    parked_at timestamptz,
    completed_at timestamptz,
    created_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, consumer, event_id),
    FOREIGN KEY (tenant_id, event_id) REFERENCES runtime.outbox_event (tenant_id, event_id),
    CONSTRAINT outbox_delivery_lease_state CHECK (
        (status = 'LEASED') = (lease_token IS NOT NULL AND lease_owner IS NOT NULL
            AND lease_expires_at IS NOT NULL AND lease_claimed_at IS NOT NULL)),
    CONSTRAINT outbox_delivery_parked_state CHECK ((status = 'PARKED') = (parked_at IS NOT NULL)),
    CONSTRAINT outbox_delivery_completed_state CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL))
);

CREATE INDEX outbox_event_created_idx ON runtime.outbox_event (tenant_id, created_at);
CREATE INDEX outbox_event_correlation_idx ON runtime.outbox_event (tenant_id, correlation_id);
CREATE INDEX outbox_delivery_due_idx
    ON runtime.outbox_delivery (tenant_id, consumer, status, next_attempt_at);
CREATE INDEX outbox_delivery_stream_idx ON runtime.outbox_delivery (tenant_id, consumer, status);
CREATE INDEX outbox_delivery_event_idx ON runtime.outbox_delivery (tenant_id, event_id);

-- Consumer deduplication receipt; deliberately independent of publication retention.
CREATE TABLE runtime.inbox (
    tenant_id uuid NOT NULL,
    consumer text NOT NULL CHECK (length(btrim(consumer)) > 0 AND length(consumer) <= 96),
    event_id uuid NOT NULL,
    processed_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, consumer, event_id)
);

-- Authorized replay history retains event identity and prior attempt counters.
CREATE TABLE runtime.replay_audit (
    tenant_id uuid NOT NULL,
    consumer text NOT NULL CHECK (length(btrim(consumer)) > 0 AND length(consumer) <= 96),
    event_id uuid NOT NULL,
    actor_id uuid NOT NULL,
    prior_attempt_count integer NOT NULL CHECK (prior_attempt_count >= 0),
    prior_replay_count integer NOT NULL CHECK (prior_replay_count >= 0),
    replayed_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, consumer, event_id, prior_replay_count)
);

-- Minimal work-scheduling metadata: tenant identifier and next due time only.
CREATE TABLE runtime.work_schedule (
    tenant_id uuid PRIMARY KEY,
    next_due_at timestamptz NOT NULL
);

ALTER TABLE runtime.outbox_event OWNER TO authority_pro_owner;
ALTER TABLE runtime.outbox_delivery OWNER TO authority_pro_owner;
ALTER TABLE runtime.inbox OWNER TO authority_pro_owner;
ALTER TABLE runtime.replay_audit OWNER TO authority_pro_owner;
ALTER TABLE runtime.work_schedule OWNER TO authority_pro_owner;

ALTER TABLE runtime.outbox_event ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.outbox_event FORCE ROW LEVEL SECURITY;
ALTER TABLE runtime.outbox_delivery ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.outbox_delivery FORCE ROW LEVEL SECURITY;
ALTER TABLE runtime.inbox ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.inbox FORCE ROW LEVEL SECURITY;
ALTER TABLE runtime.replay_audit ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.replay_audit FORCE ROW LEVEL SECURITY;
ALTER TABLE runtime.work_schedule ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.work_schedule FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_scope ON runtime.outbox_event
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON runtime.outbox_delivery
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON runtime.inbox
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON runtime.replay_audit
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON runtime.work_schedule
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

-- Scheduler metadata only; no business or payload table follows this relaxation.
CREATE POLICY scheduler_metadata_read ON runtime.work_schedule
    FOR SELECT TO authority_pro_runtime
    USING (true);

REVOKE ALL ON ALL TABLES IN SCHEMA runtime FROM PUBLIC, authority_pro_runtime;
GRANT SELECT, INSERT, DELETE ON runtime.outbox_event TO authority_pro_runtime;
GRANT SELECT, INSERT, UPDATE, DELETE ON runtime.outbox_delivery TO authority_pro_runtime;
GRANT SELECT, INSERT ON runtime.inbox TO authority_pro_runtime;
GRANT SELECT, INSERT ON runtime.replay_audit TO authority_pro_runtime;
GRANT SELECT, INSERT, UPDATE ON runtime.work_schedule TO authority_pro_runtime;
