package com.authoritypro.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Qualifies V1–V12 against the empty disposable database supplied by the CI migrations
 * job. Not discovered by default test runs; the job names it explicitly.
 */
class CiMigrationQualification {

    @Test
    void appliesEveryMigrationOnceAndKeepsTenantTablesUnderForcedRowSecurity() throws SQLException {
        String url = required("CI_MIGRATION_URL");
        String user = required("CI_MIGRATION_USER");
        String password = required("CI_MIGRATION_PASSWORD");

        Flyway flyway = Flyway.configure()
                .dataSource(url, user, password)
                .schemas("public")
                .defaultSchema("public")
                .table("flyway_schema_history")
                .createSchemas(false)
                .cleanDisabled(true)
                .baselineOnMigrate(false)
                .outOfOrder(false)
                .validateMigrationNaming(true)
                .validateOnMigrate(true)
                .ignoreMigrationPatterns("*:pending")
                .load();

        MigrateResult first = flyway.migrate();
        assertEquals(14, first.migrationsExecuted, "V1-V14 must apply on an empty database");
        flyway.validate();
        assertEquals(0, flyway.migrate().migrationsExecuted, "A second migrate must be a no-op");

        try (Connection connection = DriverManager.getConnection(url, user, password);
                Statement statement = connection.createStatement()) {
            assertEquals(
                    List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14"),
                    versions(statement),
                    "Every migration must be recorded as successful");
            assertEquals(
                    4,
                    count(
                            statement,
                            """
                    SELECT count(*) FROM information_schema.role_table_grants
                    WHERE table_schema = 'identity' AND table_name = 'login_throttle'
                      AND grantee = 'authority_pro_runtime'
                      AND privilege_type IN ('SELECT', 'INSERT', 'UPDATE', 'DELETE')
                    """),
                    "The runtime must own the durable throttle rows");
            assertThrottlePersists(url, user, password);
            assertEquals(
                    1,
                    count(
                            statement,
                            "SELECT count(*) FROM access.role_permissions "
                                    + "WHERE role_code = 'TENANT_OWNER' AND permission_code = 'platform.inventory.read'"),
                    "V5 must grant the inventory permission to TENANT_OWNER");
            assertEquals(
                    1,
                    count(
                            statement,
                            """
                    SELECT (has_column_privilege('authority_pro_provisioner', 'identity.users', 'status', 'UPDATE')
                        AND has_column_privilege('authority_pro_provisioner', 'identity.users', 'user_id', 'SELECT')
                        AND has_table_privilege('authority_pro_provisioner', 'identity.spring_session', 'DELETE')
                        AND NOT has_table_privilege('authority_pro_provisioner', 'identity.users', 'SELECT')
                        AND NOT has_table_privilege('authority_pro_provisioner', 'identity.users', 'UPDATE'))::int
                    """),
                    "V7 must grant only the closed lifecycle privileges");
            assertEquals(
                    1,
                    count(
                            statement,
                            """
                    SELECT (has_column_privilege('authority_pro_provisioner',
                            'identity.password_credentials', 'user_id', 'SELECT')
                        AND has_column_privilege('authority_pro_provisioner',
                            'identity.password_credentials', 'password_hash', 'UPDATE')
                        AND has_column_privilege('authority_pro_provisioner',
                            'identity.password_credentials', 'scheme', 'UPDATE')
                        AND has_column_privilege('authority_pro_provisioner',
                            'identity.password_credentials', 'changed_at', 'UPDATE')
                        AND NOT has_column_privilege('authority_pro_provisioner',
                            'identity.password_credentials', 'password_hash', 'SELECT')
                        AND NOT has_table_privilege('authority_pro_provisioner',
                            'identity.password_credentials', 'SELECT')
                        AND NOT has_table_privilege('authority_pro_provisioner',
                            'identity.password_credentials', 'UPDATE'))::int
                    """),
                    "V8 must grant only the closed password-reset privileges");
            assertEquals(
                    1,
                    count(
                            statement,
                            """
                    SELECT (has_schema_privilege('authority_pro_migrator', 'tenancy', 'USAGE')
                        AND has_column_privilege('authority_pro_migrator',
                            'tenancy.tenants', 'tenant_id', 'SELECT')
                        AND NOT has_column_privilege('authority_pro_migrator',
                            'tenancy.tenants', 'name', 'SELECT')
                        AND NOT has_table_privilege('authority_pro_migrator',
                            'tenancy.tenants', 'SELECT')
                        AND EXISTS (SELECT 1 FROM pg_catalog.pg_policies
                            WHERE schemaname = 'tenancy'
                              AND policyname = 'maintenance_tenant_enumeration'
                              AND cmd = 'SELECT' AND permissive = 'PERMISSIVE'))::int
                    """),
                    "V9 must grant tenant-identifier enumeration only");
            assertEquals(
                    1,
                    count(
                            statement,
                            """
                    SELECT (has_schema_privilege('authority_pro_migrator', 'audit', 'USAGE')
                        AND has_column_privilege('authority_pro_migrator',
                            'audit.tenant_records', 'tenant_id', 'SELECT')
                        AND NOT has_column_privilege('authority_pro_migrator',
                            'audit.tenant_records', 'action_code', 'SELECT')
                        AND NOT has_table_privilege('authority_pro_migrator',
                            'audit.tenant_records', 'SELECT')
                        AND EXISTS (SELECT 1 FROM pg_catalog.pg_policies
                            WHERE schemaname = 'audit'
                              AND policyname = 'maintenance_audit_tenant_enumeration'
                              AND cmd = 'SELECT' AND permissive = 'PERMISSIVE'))::int
                    """),
                    "V10 must grant audit tenant-identifier enumeration only");
            assertEquals(
                    1,
                    count(
                            statement,
                            """
                    SELECT (pg_catalog.pg_get_userbyid(nspowner) = 'authority_pro_owner'
                        AND has_schema_privilege('authority_pro_runtime', 'runtime', 'USAGE')
                        AND NOT has_schema_privilege('authority_pro_runtime', 'runtime', 'CREATE')
                        AND NOT EXISTS (
                            SELECT 1 FROM pg_catalog.pg_namespace n
                            CROSS JOIN LATERAL aclexplode(coalesce(n.nspacl, acldefault('n', n.nspowner))) a
                            WHERE n.nspname = 'runtime' AND a.grantee = 0))::int
                    FROM pg_catalog.pg_namespace WHERE nspname = 'runtime'
                    """),
                    "V11 must create the owner-owned runtime schema with least privilege");
            assertEquals(
                    1,
                    count(
                            statement,
                            """
                    SELECT (count(*) = 12
                        AND bool_and(pg_catalog.pg_get_userbyid(c.relowner) = 'authority_pro_owner')
                        AND bool_and(c.relrowsecurity AND c.relforcerowsecurity))::int
                    FROM pg_catalog.pg_class c JOIN pg_catalog.pg_namespace n ON n.oid = c.relnamespace
                    WHERE n.nspname = 'runtime' AND c.relkind = 'r'
                    """),
                    "V11 through V13 must create twelve owner-owned runtime tables under forced RLS");
            assertEquals(
                    1,
                    count(
                            statement,
                            """
                    SELECT (SELECT count(*) = 1
                        FROM pg_catalog.pg_constraint c
                        JOIN pg_catalog.pg_class t ON t.oid = c.conrelid
                        JOIN pg_catalog.pg_namespace n ON n.oid = t.relnamespace
                        WHERE n.nspname = 'runtime' AND t.relname = 'command_idempotency'
                          AND c.contype = 'p'
                          AND pg_catalog.pg_get_constraintdef(c.oid)
                              LIKE '%(tenant_id, actor_id, command_contract, idempotency_key)%')::int
                    """),
                    "V12 must scope command idempotency by tenant, actor, contract and key");
            assertEquals(
                    1,
                    count(
                            statement,
                            """
                    SELECT (SELECT count(*) = 1
                        FROM pg_catalog.pg_constraint c
                        JOIN pg_catalog.pg_class t ON t.oid = c.conrelid
                        JOIN pg_catalog.pg_namespace n ON n.oid = t.relnamespace
                        WHERE n.nspname = 'runtime' AND t.relname = 'workflow_definition'
                          AND c.contype = 'p'
                          AND pg_catalog.pg_get_constraintdef(c.oid)
                              LIKE '%(tenant_id, workflow_key, definition_version)%'
                        AND EXISTS (
                            SELECT 1 FROM pg_catalog.pg_constraint c
                            JOIN pg_catalog.pg_class t ON t.oid = c.conrelid
                            JOIN pg_catalog.pg_namespace n ON n.oid = t.relnamespace
                            WHERE n.nspname = 'runtime' AND t.relname = 'workflow_instance'
                              AND c.conname = 'workflow_instance_failed_code')
                        AND EXISTS (
                            SELECT 1 FROM pg_catalog.pg_constraint c
                            JOIN pg_catalog.pg_class t ON t.oid = c.conrelid
                            JOIN pg_catalog.pg_namespace n ON n.oid = t.relnamespace
                            WHERE n.nspname = 'runtime' AND t.relname = 'workflow_compensation'
                              AND c.conname = 'workflow_compensation_terminal_state')
                        AND EXISTS (
                            SELECT 1 FROM pg_catalog.pg_constraint c
                            JOIN pg_catalog.pg_class t ON t.oid = c.conrelid
                            JOIN pg_catalog.pg_namespace n ON n.oid = t.relnamespace
                            WHERE n.nspname = 'runtime' AND t.relname = 'workflow_step_receipt'
                              AND c.contype = 'p'
                              AND pg_catalog.pg_get_constraintdef(c.oid)
                                  LIKE '%(tenant_id, instance_id, phase, step_order)%'))::int
                    """),
                    "V13 must define the workflow ownership, state and receipt constraints");
            assertEquals(
                    1,
                    count(
                            statement,
                            """
                    SELECT (has_table_privilege('authority_pro_runtime', 'runtime.outbox_event', 'SELECT')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.outbox_event', 'INSERT')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.outbox_event', 'DELETE')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.outbox_event', 'UPDATE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.outbox_delivery', 'UPDATE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.outbox_delivery', 'DELETE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.inbox', 'INSERT')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.inbox', 'UPDATE')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.inbox', 'DELETE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.replay_audit', 'INSERT')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.replay_audit', 'UPDATE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.work_schedule', 'UPDATE')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.work_schedule', 'DELETE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.command_idempotency', 'SELECT')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.command_idempotency', 'INSERT')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.command_idempotency', 'UPDATE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.command_idempotency', 'DELETE')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.command_idempotency', 'TRUNCATE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition', 'SELECT')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition', 'INSERT')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition', 'UPDATE')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition', 'DELETE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition_step', 'SELECT')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition_step', 'INSERT')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition_step', 'DELETE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_instance', 'SELECT')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_instance', 'INSERT')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_instance', 'UPDATE')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_instance', 'DELETE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_history', 'INSERT')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_history', 'UPDATE')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_history', 'DELETE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_compensation', 'UPDATE')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_compensation', 'DELETE')
                        AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_step_receipt', 'INSERT')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_step_receipt', 'UPDATE')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_step_receipt', 'DELETE')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_instance', 'TRUNCATE')
                        AND NOT has_table_privilege('authority_pro_runtime', 'runtime.inbox', 'TRUNCATE'))::int
                    """),
                    "V11 through V13 must grant only the runtime publication, workflow, scheduling and idempotency privileges");
            assertEquals(
                    1,
                    count(
                            statement,
                            """
                    SELECT (count(*) FILTER (WHERE policyname = 'tenant_scope' AND cmd = 'ALL'
                            AND qual LIKE '%app.tenant_id%' AND with_check LIKE '%app.user_id%') = 12
                        AND count(*) FILTER (WHERE policyname = 'scheduler_metadata_read'
                            AND tablename = 'work_schedule' AND cmd = 'SELECT' AND qual = 'true'
                            AND roles @> ARRAY['authority_pro_runtime']::name[]) = 1
                        AND count(*) = 13)::int
                    FROM pg_catalog.pg_policies WHERE schemaname = 'runtime'
                    """),
                    "V11 through V13 must scope tenant policies and expose only the scheduler metadata relaxation");
            assertEquals(
                    1,
                    count(
                            statement,
                            """
                    SELECT (NOT EXISTS (
                            SELECT 1 FROM pg_catalog.pg_roles WHERE rolname = 'authority_pro_runtime'
                            AND (rolsuper OR rolbypassrls OR rolcreatedb OR rolcreaterole OR rolreplication
                                OR rolinherit OR rolconnlimit > 5))
                        AND EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname = 'authority_pro_runtime'
                            AND rolcanlogin))::int
                    """),
                    "The CI runtime login must stay least privileged and bounded");

            int protectedTables = 0;
            List<String> unprotected = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery(
                    """
                    SELECT n.nspname || '.' || c.relname, c.relrowsecurity, c.relforcerowsecurity
                    FROM pg_catalog.pg_class c
                    JOIN pg_catalog.pg_namespace n ON n.oid = c.relnamespace
                    WHERE c.relkind = 'r'
                      AND (n.nspname, c.relname) IN (
                          ('tenancy', 'tenants'), ('tenancy', 'companies'), ('tenancy', 'sites'),
                          ('tenancy', 'memberships'), ('audit', 'tenant_records'),
                          ('runtime', 'outbox_event'), ('runtime', 'outbox_delivery'),
                          ('runtime', 'inbox'), ('runtime', 'replay_audit'),
                          ('runtime', 'work_schedule'), ('runtime', 'command_idempotency'),
                          ('runtime', 'workflow_definition'), ('runtime', 'workflow_definition_step'),
                          ('runtime', 'workflow_instance'), ('runtime', 'workflow_history'),
                          ('runtime', 'workflow_compensation'), ('runtime', 'workflow_step_receipt'))
                    ORDER BY 1
                    """)) {
                while (rows.next()) {
                    protectedTables++;
                    if (!rows.getBoolean(2) || !rows.getBoolean(3)) unprotected.add(rows.getString(1));
                }
            }
            // access.membership_roles is deliberately not row-secured: it is owner-owned,
            // revoked from runtime writes and read only through scoped membership joins.
            assertEquals(17, protectedTables, "Every designed tenant table must exist");
            assertTrue(unprotected.isEmpty(), "Tenant tables without forced row security: " + unprotected);
        }
    }

    private static void assertThrottlePersists(String url, String user, String password) throws SQLException {
        var publisher = new com.authoritypro.platform.identity.infrastructure.persistence.JdbcLoginThrottle(
                new DriverManagerDataSource(url, user, password));
        var reader = new com.authoritypro.platform.identity.infrastructure.persistence.JdbcLoginThrottle(
                new DriverManagerDataSource(url, user, password));
        Instant start = Instant.now();
        try {
            for (int attempt = 1;
                    attempt <= com.authoritypro.platform.identity.domain.LoginThrottle.MAX_FAILURES;
                    attempt++) {
                assertFalse(publisher.blocked("ci-throttle-source", start));
                publisher.failed("ci-throttle-source", start);
            }
            assertTrue(
                    reader.blocked("ci-throttle-source", start.plusSeconds(1)),
                    "A second instance must observe the durable counter");
            publisher.succeeded("ci-throttle-source");
            assertFalse(reader.blocked("ci-throttle-source", start.plusSeconds(2)));
        } finally {
            publisher.succeeded("ci-throttle-source");
        }
    }

    private static List<String> versions(Statement statement) throws SQLException {
        List<String> versions = new ArrayList<>();
        try (ResultSet rows = statement.executeQuery(
                "SELECT version FROM public.flyway_schema_history WHERE success ORDER BY installed_rank")) {
            while (rows.next()) versions.add(rows.getString(1));
        }
        return versions;
    }

    private static long count(Statement statement, String sql) throws SQLException {
        try (ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getLong(1);
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        assertFalse(value == null || value.isBlank(), name + " must be set by the CI migrations job");
        return value;
    }
}
