-- Federated identity links to the Authority Control Center OIDC provider (ADR-0037).
-- No secret or token is stored: only the (issuer, subject) pair bound to a local account.

CREATE TABLE identity.oidc_identities (
    issuer text NOT NULL CHECK (char_length(issuer) BETWEEN 1 AND 512),
    subject text NOT NULL CHECK (char_length(subject) BETWEEN 1 AND 128),
    user_id uuid NOT NULL REFERENCES identity.users (user_id) ON UPDATE RESTRICT ON DELETE RESTRICT,
    email_normalized text CHECK (email_normalized IS NULL OR char_length(email_normalized) BETWEEN 3 AND 320),
    linked_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    last_login_at timestamptz,
    PRIMARY KEY (issuer, subject),
    CONSTRAINT oidc_identities_issuer_user_unique UNIQUE (issuer, user_id)
);

CREATE INDEX oidc_identities_user_idx ON identity.oidc_identities (user_id);

ALTER TABLE identity.oidc_identities OWNER TO authority_pro_owner;

REVOKE ALL ON identity.oidc_identities FROM PUBLIC, authority_pro_runtime, authority_pro_provisioner;

-- The runtime binds a verified federated subject to an existing local account and refreshes
-- the last-login marker; it cannot delete a link or read anything else.
GRANT SELECT, INSERT, UPDATE ON identity.oidc_identities TO authority_pro_runtime;
