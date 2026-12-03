-- Guarded operator password reset. No business module and no new relation.
-- Column grants only: the provisioner can lock one credential row and rewrite the hash metadata,
-- but can never read a stored hash or touch the whole credential table.

GRANT SELECT (user_id) ON identity.password_credentials TO authority_pro_provisioner;
GRANT UPDATE (password_hash, scheme, changed_at)
    ON identity.password_credentials TO authority_pro_provisioner;
