-- ADR-0031 workflow runtime. Runtime owns durable workflow execution state on top of
-- the single ADR-0006 outbox/scheduler primitive; COMMANDER semantics stay in the runtime root.
CREATE TABLE runtime.workflow_definition (
    tenant_id uuid NOT NULL,
    workflow_key text NOT NULL CHECK (workflow_key ~ '^[a-z0-9][a-z0-9._-]{0,127}$'),
    definition_version integer NOT NULL CHECK (definition_version > 0),
    published_by uuid NOT NULL,
    published_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, workflow_key, definition_version)
);

CREATE TABLE runtime.workflow_definition_step (
    tenant_id uuid NOT NULL,
    workflow_key text NOT NULL,
    definition_version integer NOT NULL,
    step_order integer NOT NULL CHECK (step_order BETWEEN 1 AND 64),
    step_key text NOT NULL CHECK (step_key ~ '^[a-z0-9][a-z0-9._-]{0,63}$'),
    contract text NOT NULL CHECK (contract ~ '^[a-z0-9][a-z0-9._-]{0,127}$'),
    contract_version integer NOT NULL CHECK (contract_version > 0),
    mode text NOT NULL CHECK (mode IN ('NORMAL', 'APPROVAL')),
    max_attempts integer NOT NULL CHECK (max_attempts BETWEEN 1 AND 8),
    timeout_seconds integer NOT NULL CHECK (timeout_seconds BETWEEN 1 AND 3600),
    compensation_contract text CHECK (compensation_contract IS NULL
        OR compensation_contract ~ '^[a-z0-9][a-z0-9._-]{0,127}$'),
    compensation_version integer CHECK (compensation_version IS NULL OR compensation_version > 0),
    PRIMARY KEY (tenant_id, workflow_key, definition_version, step_order),
    UNIQUE (tenant_id, workflow_key, definition_version, step_key),
    FOREIGN KEY (tenant_id, workflow_key, definition_version)
        REFERENCES runtime.workflow_definition (tenant_id, workflow_key, definition_version),
    CONSTRAINT workflow_step_compensation_pair
        CHECK ((compensation_contract IS NULL) = (compensation_version IS NULL)),
    CONSTRAINT workflow_step_approval_has_no_compensation
        CHECK (mode = 'NORMAL' OR (compensation_contract IS NULL AND compensation_version IS NULL))
);

CREATE TABLE runtime.workflow_instance (
    tenant_id uuid NOT NULL,
    instance_id uuid NOT NULL,
    workflow_key text NOT NULL,
    definition_version integer NOT NULL,
    status text NOT NULL CHECK (status IN ('RUNNING', 'WAITING_APPROVAL', 'SUSPENDED', 'COMPENSATING',
        'COMPLETED', 'FAILED', 'CANCELLED')),
    current_step_order integer CHECK (current_step_order IS NULL OR current_step_order BETWEEN 1 AND 64),
    attempt_count integer NOT NULL DEFAULT 0 CHECK (attempt_count BETWEEN 0 AND 8),
    input_payload text NOT NULL CHECK (octet_length(input_payload) BETWEEN 1 AND 65536),
    correlation_id uuid NOT NULL,
    initiator_actor_id uuid NOT NULL,
    lease_owner text CHECK (lease_owner IS NULL OR (length(btrim(lease_owner)) > 0 AND length(lease_owner) <= 128)),
    lease_token uuid,
    lease_expires_at timestamptz,
    lease_claimed_at timestamptz,
    next_action_at timestamptz,
    failure_code text CHECK (failure_code IS NULL OR failure_code ~ '^[A-Z0-9_]{1,64}$'),
    compensation_target text CHECK (compensation_target IS NULL OR compensation_target IN ('FAILED', 'CANCELLED')),
    version bigint NOT NULL CHECK (version > 0),
    history_count bigint NOT NULL DEFAULT 0 CHECK (history_count >= 0),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    completed_at timestamptz,
    PRIMARY KEY (tenant_id, instance_id),
    FOREIGN KEY (tenant_id, workflow_key, definition_version)
        REFERENCES runtime.workflow_definition (tenant_id, workflow_key, definition_version),
    CONSTRAINT workflow_instance_lease_state CHECK (
        (lease_owner IS NULL AND lease_token IS NULL AND lease_expires_at IS NULL AND lease_claimed_at IS NULL)
        OR (lease_owner IS NOT NULL AND lease_token IS NOT NULL AND lease_expires_at IS NOT NULL
            AND lease_claimed_at IS NOT NULL)),
    CONSTRAINT workflow_instance_lease_active_only CHECK (
        lease_token IS NULL OR status IN ('RUNNING', 'COMPENSATING')),
    CONSTRAINT workflow_instance_next_action_state CHECK (
        (status IN ('RUNNING', 'COMPENSATING')) = (next_action_at IS NOT NULL)),
    CONSTRAINT workflow_instance_terminal_state CHECK (
        (status IN ('COMPLETED', 'FAILED', 'CANCELLED')) = (completed_at IS NOT NULL)),
    CONSTRAINT workflow_instance_compensation_target_state CHECK (
        (status = 'COMPENSATING') = (compensation_target IS NOT NULL)),
    CONSTRAINT workflow_instance_failed_code CHECK (status <> 'FAILED' OR failure_code IS NOT NULL)
);

CREATE INDEX workflow_instance_due_idx
    ON runtime.workflow_instance (tenant_id, status, next_action_at);
CREATE INDEX workflow_instance_definition_idx
    ON runtime.workflow_instance (tenant_id, workflow_key, definition_version);

CREATE TABLE runtime.workflow_history (
    tenant_id uuid NOT NULL,
    instance_id uuid NOT NULL,
    history_order bigint NOT NULL CHECK (history_order > 0),
    event_type text NOT NULL CHECK (event_type IN (
        'INSTANCE_STARTED', 'STEP_STARTED', 'STEP_COMPLETED', 'STEP_RETRY_SCHEDULED', 'STEP_FAILED',
        'APPROVAL_REQUESTED', 'APPROVAL_GRANTED', 'APPROVAL_REJECTED',
        'INSTANCE_SUSPENDED', 'INSTANCE_RESUMED',
        'COMPENSATION_STARTED', 'COMPENSATION_STEP_STARTED', 'COMPENSATION_STEP_COMPLETED',
        'COMPENSATION_STEP_RETRY_SCHEDULED', 'COMPENSATION_STEP_FAILED',
        'INSTANCE_COMPLETED', 'INSTANCE_FAILED', 'INSTANCE_CANCELLED')),
    step_order integer CHECK (step_order IS NULL OR step_order BETWEEN 1 AND 64),
    detail_code text CHECK (detail_code IS NULL OR detail_code ~ '^[A-Za-z0-9][A-Za-z0-9._:-]{0,127}$'),
    actor_id uuid NOT NULL,
    occurred_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, instance_id, history_order),
    FOREIGN KEY (tenant_id, instance_id) REFERENCES runtime.workflow_instance (tenant_id, instance_id)
);

CREATE TABLE runtime.workflow_compensation (
    tenant_id uuid NOT NULL,
    instance_id uuid NOT NULL,
    step_order integer NOT NULL CHECK (step_order BETWEEN 1 AND 64),
    step_key text NOT NULL,
    contract text NOT NULL CHECK (contract ~ '^[a-z0-9][a-z0-9._-]{0,127}$'),
    contract_version integer NOT NULL CHECK (contract_version > 0),
    status text NOT NULL CHECK (status IN ('PENDING', 'LEASED', 'COMPLETED', 'FAILED')),
    attempt_count integer NOT NULL DEFAULT 0 CHECK (attempt_count BETWEEN 0 AND 8),
    max_attempts integer NOT NULL CHECK (max_attempts BETWEEN 1 AND 8),
    timeout_seconds integer NOT NULL CHECK (timeout_seconds BETWEEN 1 AND 3600),
    last_error_code text CHECK (last_error_code IS NULL OR last_error_code ~ '^[A-Z0-9_]{1,64}$'),
    started_at timestamptz,
    completed_at timestamptz,
    PRIMARY KEY (tenant_id, instance_id, step_order),
    FOREIGN KEY (tenant_id, instance_id) REFERENCES runtime.workflow_instance (tenant_id, instance_id),
    CONSTRAINT workflow_compensation_terminal_state CHECK (
        (status IN ('COMPLETED', 'FAILED')) = (completed_at IS NOT NULL))
);

CREATE TABLE runtime.workflow_step_receipt (
    tenant_id uuid NOT NULL,
    instance_id uuid NOT NULL,
    phase text NOT NULL CHECK (phase IN ('STEP', 'COMPENSATION')),
    step_order integer NOT NULL CHECK (step_order BETWEEN 1 AND 64),
    attempt_count integer NOT NULL CHECK (attempt_count > 0),
    contract text NOT NULL CHECK (contract ~ '^[a-z0-9][a-z0-9._-]{0,127}$'),
    contract_version integer NOT NULL CHECK (contract_version > 0),
    executed_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, instance_id, phase, step_order),
    FOREIGN KEY (tenant_id, instance_id) REFERENCES runtime.workflow_instance (tenant_id, instance_id)
);

ALTER TABLE runtime.workflow_definition OWNER TO authority_pro_owner;
ALTER TABLE runtime.workflow_definition_step OWNER TO authority_pro_owner;
ALTER TABLE runtime.workflow_instance OWNER TO authority_pro_owner;
ALTER TABLE runtime.workflow_history OWNER TO authority_pro_owner;
ALTER TABLE runtime.workflow_compensation OWNER TO authority_pro_owner;
ALTER TABLE runtime.workflow_step_receipt OWNER TO authority_pro_owner;

ALTER TABLE runtime.workflow_definition ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.workflow_definition FORCE ROW LEVEL SECURITY;
ALTER TABLE runtime.workflow_definition_step ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.workflow_definition_step FORCE ROW LEVEL SECURITY;
ALTER TABLE runtime.workflow_instance ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.workflow_instance FORCE ROW LEVEL SECURITY;
ALTER TABLE runtime.workflow_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.workflow_history FORCE ROW LEVEL SECURITY;
ALTER TABLE runtime.workflow_compensation ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.workflow_compensation FORCE ROW LEVEL SECURITY;
ALTER TABLE runtime.workflow_step_receipt ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.workflow_step_receipt FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_scope ON runtime.workflow_definition
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON runtime.workflow_definition_step
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON runtime.workflow_instance
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON runtime.workflow_history
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON runtime.workflow_compensation
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY tenant_scope ON runtime.workflow_step_receipt
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

REVOKE ALL ON TABLE runtime.workflow_definition FROM PUBLIC, authority_pro_runtime;
REVOKE ALL ON TABLE runtime.workflow_definition_step FROM PUBLIC, authority_pro_runtime;
REVOKE ALL ON TABLE runtime.workflow_instance FROM PUBLIC, authority_pro_runtime;
REVOKE ALL ON TABLE runtime.workflow_history FROM PUBLIC, authority_pro_runtime;
REVOKE ALL ON TABLE runtime.workflow_compensation FROM PUBLIC, authority_pro_runtime;
REVOKE ALL ON TABLE runtime.workflow_step_receipt FROM PUBLIC, authority_pro_runtime;

GRANT SELECT, INSERT ON runtime.workflow_definition TO authority_pro_runtime;
GRANT SELECT, INSERT ON runtime.workflow_definition_step TO authority_pro_runtime;
GRANT SELECT, INSERT, UPDATE ON runtime.workflow_instance TO authority_pro_runtime;
GRANT SELECT, INSERT ON runtime.workflow_history TO authority_pro_runtime;
GRANT SELECT, INSERT, UPDATE ON runtime.workflow_compensation TO authority_pro_runtime;
GRANT SELECT, INSERT ON runtime.workflow_step_receipt TO authority_pro_runtime;
