-- Guarded local operator lifecycle. No business module and no new relation.
-- The provisioner resolves one account by login, flips status/revision and purges its sessions.

-- Column grants only: the provisioner still has no table-level SELECT or UPDATE on users.
GRANT SELECT (user_id, login_normalized, status, authorization_revision)
    ON identity.users TO authority_pro_provisioner;
GRANT UPDATE (status, authorization_revision)
    ON identity.users TO authority_pro_provisioner;

-- Session identifiers and attributes stay unreadable; only a forced purge is allowed.
GRANT SELECT (principal_name) ON identity.spring_session TO authority_pro_provisioner;
GRANT DELETE ON identity.spring_session, identity.spring_session_attributes
    TO authority_pro_provisioner;
