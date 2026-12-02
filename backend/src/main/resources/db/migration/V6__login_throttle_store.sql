-- Durable per-source login throttle: failures survive restarts and are shared by every
-- application instance. The row exists before authentication, so it carries no tenant
-- context and no row security; it holds a bounded source key, a window start and a count.
CREATE TABLE identity.login_throttle (
    source varchar(64) PRIMARY KEY,
    window_started_at timestamptz NOT NULL,
    failures smallint NOT NULL CHECK (failures > 0),
    updated_at timestamptz NOT NULL
);

CREATE INDEX login_throttle_updated ON identity.login_throttle (updated_at DESC);

ALTER TABLE identity.login_throttle OWNER TO authority_pro_owner;

REVOKE ALL ON identity.login_throttle FROM PUBLIC, authority_pro_runtime, authority_pro_provisioner;

GRANT SELECT, INSERT, UPDATE, DELETE ON identity.login_throttle TO authority_pro_runtime;
