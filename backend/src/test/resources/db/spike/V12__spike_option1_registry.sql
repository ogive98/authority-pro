-- ADR-0006 spike V12 — forward migration for option 1 (Spring Modulith JDBC events),
-- disposable database authority_pro_ld_spike only, test scope only.
-- The framework V2 structure (id, listener_id, event_type, serialized_event,
-- publication_date, completion_date, status, completion_attempts, last_resubmission_date)
-- carries no tenant column; tenant_id and its tenant-scoped RLS policy are spike adapter
-- additions on top of the stock layout.
CREATE TABLE spike.event_publication (
    id uuid NOT NULL,
    listener_id text NOT NULL,
    event_type text NOT NULL,
    serialized_event text NOT NULL,
    publication_date timestamptz NOT NULL,
    completion_date timestamptz,
    status text,
    completion_attempts integer,
    last_resubmission_date timestamptz,
    tenant_id uuid NOT NULL DEFAULT nullif(current_setting('app.tenant_id', true), '')::uuid,
    PRIMARY KEY (id)
);
CREATE INDEX event_publication_serialized_event_hash_idx
    ON spike.event_publication USING hash (serialized_event);
CREATE INDEX event_publication_by_completion_date_idx
    ON spike.event_publication (completion_date);

CREATE TABLE spike.snapshot_event_publication (LIKE spike.event_publication);

ALTER TABLE spike.event_publication OWNER TO authority_pro_owner;
ALTER TABLE spike.event_publication ENABLE ROW LEVEL SECURITY;
ALTER TABLE spike.event_publication FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_scope ON spike.event_publication
    FOR ALL TO authority_pro_owner, authority_pro_runtime
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
        AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL);

REVOKE ALL ON spike.event_publication FROM PUBLIC, authority_pro_runtime;
GRANT SELECT, INSERT, UPDATE, DELETE ON spike.event_publication TO authority_pro_runtime;
