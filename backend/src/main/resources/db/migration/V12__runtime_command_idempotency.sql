-- ADR-0006 outbox contract §7 command idempotency. Runtime owns minimal committed result state;
-- sensitive request and response bodies are never stored.
CREATE TABLE runtime.command_idempotency (
    tenant_id uuid NOT NULL,
    actor_id uuid NOT NULL,
    command_contract text NOT NULL CHECK (command_contract ~ '^[a-z0-9][a-z0-9._-]{0,127}$'),
    command_version integer NOT NULL CHECK (command_version > 0),
    idempotency_key text NOT NULL CHECK (idempotency_key ~ '^[A-Za-z0-9._~:-]{8,128}$'),
    company_id uuid,
    site_id uuid,
    request_fingerprint text NOT NULL CHECK (request_fingerprint ~ '^[a-f0-9]{64}$'),
    status text NOT NULL CHECK (status IN ('IN_PROGRESS', 'COMPLETED')),
    result_reference text CHECK (result_reference IS NULL
        OR (length(btrim(result_reference)) > 0 AND length(result_reference) <= 256)),
    result_revision bigint CHECK (result_revision IS NULL OR result_revision >= 0),
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    completed_at timestamptz,
    PRIMARY KEY (tenant_id, actor_id, command_contract, idempotency_key),
    CONSTRAINT command_idempotency_scope CHECK (site_id IS NULL OR company_id IS NOT NULL),
    CONSTRAINT command_idempotency_retention CHECK (expires_at > created_at),
    CONSTRAINT command_idempotency_state CHECK (
        (status = 'IN_PROGRESS' AND result_reference IS NULL AND result_revision IS NULL
            AND completed_at IS NULL)
        OR (status = 'COMPLETED' AND result_reference IS NOT NULL AND result_revision IS NOT NULL
            AND completed_at IS NOT NULL))
);

CREATE INDEX command_idempotency_expiry_idx ON runtime.command_idempotency (tenant_id, expires_at);

ALTER TABLE runtime.command_idempotency OWNER TO authority_pro_owner;
ALTER TABLE runtime.command_idempotency ENABLE ROW LEVEL SECURITY;
ALTER TABLE runtime.command_idempotency FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_scope ON runtime.command_idempotency
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

REVOKE ALL ON TABLE runtime.command_idempotency FROM PUBLIC, authority_pro_runtime;
GRANT SELECT, INSERT, UPDATE, DELETE ON runtime.command_idempotency TO authority_pro_runtime;
