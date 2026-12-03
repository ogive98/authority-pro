-- Audit retention needs the list of tenant identifiers before it can enter the forced
-- tenant scope one tenant at a time. The maintenance identity may read identifiers only:
-- the tenant label is not granted, and every other tenant table stays inaccessible.
-- A row-level policy is still required because tenancy.tenants forces row security for all roles.

GRANT USAGE ON SCHEMA tenancy TO authority_pro_migrator;
GRANT SELECT (tenant_id) ON tenancy.tenants TO authority_pro_migrator;
CREATE POLICY maintenance_tenant_enumeration ON tenancy.tenants
    FOR SELECT TO authority_pro_migrator
    USING (true);
