-- Retention must also reach audit rows whose tenant no longer exists in tenancy.tenants;
-- the tenancy-only enumeration of V9 never lists them. The maintenance identity may read
-- the audit tenant identifier only: no other audit column is granted, and the policy makes
-- those identifiers visible without a tenant context. Every count and purge still runs as
-- authority_pro_owner.
GRANT USAGE ON SCHEMA audit TO authority_pro_migrator;
GRANT SELECT (tenant_id) ON audit.tenant_records TO authority_pro_migrator;
CREATE POLICY maintenance_audit_tenant_enumeration ON audit.tenant_records
    FOR SELECT TO authority_pro_migrator
    USING (true);
