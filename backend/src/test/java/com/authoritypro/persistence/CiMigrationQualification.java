package com.authoritypro.persistence;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Qualifies V1–V5 against the empty disposable database supplied by the CI migrations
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
                .schemas("public").defaultSchema("public").table("flyway_schema_history")
                .createSchemas(false).cleanDisabled(true).baselineOnMigrate(false)
                .outOfOrder(false).validateMigrationNaming(true).validateOnMigrate(true)
                .ignoreMigrationPatterns("*:pending")
                .load();

        MigrateResult first = flyway.migrate();
        assertEquals(5, first.migrationsExecuted, "V1-V5 must apply on an empty database");
        flyway.validate();
        assertEquals(0, flyway.migrate().migrationsExecuted, "A second migrate must be a no-op");

        try (Connection connection = DriverManager.getConnection(url, user, password);
                Statement statement = connection.createStatement()) {
            assertEquals(List.of("1", "2", "3", "4", "5"), versions(statement),
                    "Every migration must be recorded as successful");
            assertEquals(1, count(statement, "SELECT count(*) FROM access.role_permissions "
                            + "WHERE role_code = 'TENANT_OWNER' AND permission_code = 'platform.inventory.read'"),
                    "V5 must grant the inventory permission to TENANT_OWNER");

            int protectedTables = 0;
            List<String> unprotected = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery("""
                    SELECT n.nspname || '.' || c.relname, c.relrowsecurity, c.relforcerowsecurity
                    FROM pg_catalog.pg_class c
                    JOIN pg_catalog.pg_namespace n ON n.oid = c.relnamespace
                    WHERE c.relkind = 'r'
                      AND (n.nspname, c.relname) IN (
                          ('tenancy', 'tenants'), ('tenancy', 'companies'), ('tenancy', 'sites'),
                          ('tenancy', 'memberships'), ('audit', 'tenant_records'))
                    ORDER BY 1
                    """)) {
                while (rows.next()) {
                    protectedTables++;
                    if (!rows.getBoolean(2) || !rows.getBoolean(3)) unprotected.add(rows.getString(1));
                }
            }
            // access.membership_roles is deliberately not row-secured: it is owner-owned,
            // revoked from runtime writes and read only through scoped membership joins.
            assertEquals(5, protectedTables, "Every designed tenant table must exist");
            assertTrue(unprotected.isEmpty(), "Tenant tables without forced row security: " + unprotected);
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
