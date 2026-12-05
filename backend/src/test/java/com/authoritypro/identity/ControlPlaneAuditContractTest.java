package com.authoritypro.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.identity.infrastructure.persistence.JdbcAccountLifecycleAudit;
import com.authoritypro.platform.identity.infrastructure.persistence.JdbcPasswordResetAudit;
import com.authoritypro.platform.identity.infrastructure.persistence.JdbcProvisioningAudit;
import com.authoritypro.platform.identity.infrastructure.persistence.JdbcSessionRevocationAudit;
import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Pins the documented control-plane exception: action codes, schema levels and bounded metadata. */
class ControlPlaneAuditContractTest {
    private static final UUID OPERATOR = UUID.randomUUID();
    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID OPERATION = UUID.randomUUID();

    @Test
    void provisioningWritesOnlyTheApprovedControlPlaneFields() throws SQLException {
        Capture capture = new Capture();

        new JdbcProvisioningAudit().operatorProvisioned(capture.connection, OPERATOR, OPERATION);

        String sql = normalized(capture.statements);
        assertControlColumns(sql);
        assertEquals(5, capture.queryTimeout());
        assertTrue(sql.contains("'operator', 'operator'"));
        assertTrue(sql.contains("NULL, 1, ?::jsonb"));
        assertEquals(ACTION_CODE, capture.param(2));
        assertEquals(OPERATOR, capture.param(3));
        assertEquals(OPERATOR.toString(), capture.param(4));
        assertEquals(OPERATION, capture.param(5));
        assertFalse(capture.param(6).toString().contains("password"));
        assertTrue(capture.param(6).toString().contains("\"operatorRef\":\"" + OPERATOR + "\""));
        assertTrue(capture.param(6).toString().contains("\"revision\":\"1\""));
        assertEquals(Set.of("operatorRef", "revision"), keys(capture.param(6).toString()));
    }

    @Test
    void accountLifecyclePinsBothActionsAndSchemaVersionTwo() throws SQLException {
        Capture disabled = new Capture();
        new JdbcAccountLifecycleAudit()
                .accountChanged(
                        disabled.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.disabled",
                        "active",
                        "disabled",
                        4,
                        2,
                        OPERATION);
        String disabledSql = normalized(disabled.statements);
        assertControlColumns(disabledSql);
        assertEquals(5, disabled.queryTimeout());
        assertTrue(disabledSql.contains("'operator', 'account'"));
        assertTrue(disabledSql.contains("NULL, 2, ?::jsonb"));
        assertEquals("identity.account.disabled", disabled.param(2));
        assertEquals(ACCOUNT.toString(), disabled.param(4));
        assertTrue(disabled.param(6).toString().contains("\"previousStatus\":\"active\""));
        assertTrue(disabled.param(6).toString().contains("\"status\":\"disabled\""));
        assertTrue(disabled.param(6).toString().contains("\"revision\":\"4\""));
        assertTrue(disabled.param(6).toString().contains("\"sessionsRevoked\":\"2\""));
        assertEquals(
                Set.of("operatorRef", "previousStatus", "status", "revision", "sessionsRevoked"),
                keys(disabled.param(6).toString()));

        Capture enabled = new Capture();
        new JdbcAccountLifecycleAudit()
                .accountChanged(
                        enabled.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.enabled",
                        "disabled",
                        "active",
                        5,
                        0,
                        OPERATION);
        String enabledSql = normalized(enabled.statements);
        assertEquals("identity.account.enabled", enabled.param(2));
        assertTrue(enabledSql.contains("NULL, 2, ?::jsonb"));
        assertTrue(enabled.param(6).toString().contains("\"status\":\"active\""));
    }

    @Test
    void nullReferencesAreRefusedBeforeAnyStatement() {
        Capture capture = new Capture();
        JdbcProvisioningAudit provisioning = new JdbcProvisioningAudit();
        assertThrows(SQLException.class, () -> provisioning.operatorProvisioned(null, OPERATOR, OPERATION));
        assertThrows(SQLException.class, () -> provisioning.operatorProvisioned(capture.connection, null, OPERATION));
        assertThrows(SQLException.class, () -> provisioning.operatorProvisioned(capture.connection, OPERATOR, null));

        JdbcAccountLifecycleAudit lifecycle = new JdbcAccountLifecycleAudit();
        assertThrows(
                SQLException.class,
                () -> lifecycle.accountChanged(
                        null, OPERATOR, ACCOUNT, "identity.account.disabled", "active", "disabled", 1, 0, OPERATION));
        assertThrows(
                SQLException.class,
                () -> lifecycle.accountChanged(
                        capture.connection,
                        null,
                        ACCOUNT,
                        "identity.account.disabled",
                        "active",
                        "disabled",
                        1,
                        0,
                        OPERATION));
        assertThrows(
                SQLException.class,
                () -> lifecycle.accountChanged(
                        capture.connection,
                        OPERATOR,
                        null,
                        "identity.account.disabled",
                        "active",
                        "disabled",
                        1,
                        0,
                        OPERATION));
        assertThrows(
                SQLException.class,
                () -> lifecycle.accountChanged(
                        capture.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.disabled",
                        "active",
                        "disabled",
                        1,
                        0,
                        null));
        assertThrows(
                SQLException.class,
                () -> lifecycle.accountChanged(
                        capture.connection, OPERATOR, ACCOUNT, null, "active", "disabled", 1, 0, OPERATION));
        assertThrows(
                SQLException.class,
                () -> lifecycle.accountChanged(
                        capture.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.disabled",
                        null,
                        "disabled",
                        1,
                        0,
                        OPERATION));
        assertThrows(
                SQLException.class,
                () -> lifecycle.accountChanged(
                        capture.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.disabled",
                        "active",
                        null,
                        1,
                        0,
                        OPERATION));

        JdbcPasswordResetAudit reset = new JdbcPasswordResetAudit();
        assertThrows(SQLException.class, () -> reset.credentialReset(null, OPERATOR, ACCOUNT, 1, 0, OPERATION));
        assertThrows(
                SQLException.class, () -> reset.credentialReset(capture.connection, null, ACCOUNT, 1, 0, OPERATION));
        assertThrows(
                SQLException.class, () -> reset.credentialReset(capture.connection, OPERATOR, null, 1, 0, OPERATION));
        assertThrows(
                SQLException.class, () -> reset.credentialReset(capture.connection, OPERATOR, ACCOUNT, 1, 0, null));

        JdbcSessionRevocationAudit revocation = new JdbcSessionRevocationAudit();
        assertThrows(SQLException.class, () -> revocation.sessionsRevoked(null, OPERATOR, ACCOUNT, 0, OPERATION));
        assertThrows(
                SQLException.class, () -> revocation.sessionsRevoked(capture.connection, null, ACCOUNT, 0, OPERATION));
        assertThrows(
                SQLException.class, () -> revocation.sessionsRevoked(capture.connection, OPERATOR, null, 0, OPERATION));
        assertThrows(
                SQLException.class, () -> revocation.sessionsRevoked(capture.connection, OPERATOR, ACCOUNT, 0, null));

        assertEquals(List.of(), capture.statements);
        assertTrue(capture.params.isEmpty());
    }

    @Test
    void malformedLifecycleFieldsAreRefusedBeforeAnyStatement() {
        Capture capture = new Capture();
        JdbcAccountLifecycleAudit adapter = new JdbcAccountLifecycleAudit();

        assertThrows(
                SQLException.class,
                () -> adapter.accountChanged(
                        capture.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.deleted",
                        "active",
                        "disabled",
                        1,
                        0,
                        OPERATION));
        assertThrows(
                SQLException.class,
                () -> adapter.accountChanged(
                        capture.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.disabled",
                        "unknown",
                        "disabled",
                        1,
                        0,
                        OPERATION));
        assertThrows(
                SQLException.class,
                () -> adapter.accountChanged(
                        capture.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.disabled",
                        "active",
                        "disabled",
                        0,
                        0,
                        OPERATION));
        assertThrows(
                SQLException.class,
                () -> adapter.accountChanged(
                        capture.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.disabled",
                        "active",
                        "disabled",
                        1,
                        -1,
                        OPERATION));
        assertThrows(
                SQLException.class,
                () -> adapter.accountChanged(
                        capture.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.disabled",
                        "active",
                        "active",
                        1,
                        0,
                        OPERATION));
        assertThrows(
                SQLException.class,
                () -> adapter.accountChanged(
                        capture.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.enabled",
                        "disabled",
                        "disabled",
                        1,
                        0,
                        OPERATION));
        assertEquals(List.of(), capture.statements);
        assertTrue(capture.params.isEmpty());
    }

    @Test
    void passwordResetWritesNoCredentialMaterial() throws SQLException {
        Capture capture = new Capture();

        new JdbcPasswordResetAudit().credentialReset(capture.connection, OPERATOR, ACCOUNT, 7, 3, OPERATION);

        String sql = normalized(capture.statements);
        assertControlColumns(sql);
        assertEquals(5, capture.queryTimeout());
        assertTrue(sql.contains("'identity.password.reset'"));
        assertTrue(sql.contains("NULL, 2, ?::jsonb"));
        assertEquals(OPERATOR, capture.param(2));
        assertEquals(ACCOUNT.toString(), capture.param(3));
        String metadata = capture.param(5).toString();
        assertTrue(metadata.contains("\"credentialScheme\":\"bcrypt\""));
        assertTrue(metadata.contains("\"revision\":\"7\""));
        assertTrue(metadata.contains("\"sessionsRevoked\":\"3\""));
        assertTrue(!metadata.contains("password") && !metadata.contains("$2"));
        assertEquals(Set.of("operatorRef", "credentialScheme", "revision", "sessionsRevoked"), keys(metadata));

        Capture invalid = new Capture();
        JdbcPasswordResetAudit adapter = new JdbcPasswordResetAudit();
        assertThrows(
                SQLException.class,
                () -> adapter.credentialReset(invalid.connection, OPERATOR, ACCOUNT, 0, 0, OPERATION));
        assertThrows(
                SQLException.class,
                () -> adapter.credentialReset(invalid.connection, OPERATOR, ACCOUNT, 1, -1, OPERATION));
        assertEquals(List.of(), invalid.statements);
    }

    @Test
    void operatorRevocationKeepsTheSubjectReferenceAndSchemaVersionTwo() throws SQLException {
        Capture capture = new Capture();

        new JdbcSessionRevocationAudit().sessionsRevoked(capture.connection, OPERATOR, ACCOUNT, 5, OPERATION);

        String sql = normalized(capture.statements);
        assertControlColumns(sql);
        assertEquals(5, capture.queryTimeout());
        assertTrue(sql.contains("'identity.sessions.revoked_all'"));
        assertTrue(sql.contains("'operator', 'subject'"));
        assertTrue(sql.contains("NULL, 2, ?::jsonb"));
        assertEquals(OPERATOR, capture.param(2));
        assertEquals(ACCOUNT.toString(), capture.param(3));
        String metadata = capture.param(5).toString();
        assertTrue(metadata.contains("\"subjectRef\":\"" + ACCOUNT + "\""));
        assertTrue(metadata.contains("\"sessionsRevoked\":\"5\""));
        assertEquals(Set.of("operatorRef", "subjectRef", "sessionsRevoked"), keys(metadata));

        Capture invalid = new Capture();
        assertThrows(SQLException.class, () -> new JdbcSessionRevocationAudit()
                .sessionsRevoked(invalid.connection, OPERATOR, ACCOUNT, -1, OPERATION));
        assertEquals(List.of(), invalid.statements);
    }

    @Test
    void aMissingReturnedTimestampIsRefused() {
        Capture capture = new Capture(false);

        assertThrows(SQLException.class, () -> new JdbcProvisioningAudit()
                .operatorProvisioned(capture.connection, OPERATOR, OPERATION));
        assertThrows(SQLException.class, () -> new JdbcAccountLifecycleAudit()
                .accountChanged(
                        capture.connection,
                        OPERATOR,
                        ACCOUNT,
                        "identity.account.disabled",
                        "active",
                        "disabled",
                        1,
                        0,
                        OPERATION));
        assertThrows(SQLException.class, () -> new JdbcPasswordResetAudit()
                .credentialReset(capture.connection, OPERATOR, ACCOUNT, 1, 0, OPERATION));
        assertThrows(SQLException.class, () -> new JdbcSessionRevocationAudit()
                .sessionsRevoked(capture.connection, OPERATOR, ACCOUNT, 0, OPERATION));
        assertEquals(4, capture.statements.size());
    }

    @Test
    void onlyTheFourApprovedAdaptersAndTheAuditStoreInsertControlPlaneRecords() throws IOException {
        Path sourceRoot = Path.of("src/main/java/com/authoritypro/platform");
        try (Stream<Path> files = Files.walk(sourceRoot)) {
            List<String> writers = files.filter(Files::isRegularFile)
                    .filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> contains(file, "INSERT INTO audit.control_plane_records"))
                    .map(file -> sourceRoot.relativize(file).toString().replace('\\', '/'))
                    .sorted()
                    .toList();
            assertEquals(APPROVED_WRITERS, writers);
        }
    }

    @Test
    void eachApprovedWriterContainsExactlyOneControlPlaneInsert() throws IOException {
        Path sourceRoot = Path.of("src/main/java/com/authoritypro/platform");
        for (String writer : APPROVED_WRITERS) {
            String source = Files.readString(sourceRoot.resolve(writer));
            assertEquals(
                    1,
                    occurrences(source, "INSERT INTO audit.control_plane_records"),
                    writer + " must keep exactly one control-plane insert");
        }
    }

    @Test
    void theAuditMigrationStillDeclaresTheColumnsTheAdaptersWrite() throws IOException {
        String migration = Files.readString(Path.of("src/main/resources/db/migration/V2__audit_foundation.sql"));
        int start = migration.indexOf("CREATE TABLE audit.control_plane_records (");
        int end = migration.indexOf(");", start);
        assertTrue(start >= 0 && end > start, "control_plane_records declaration is missing");
        String block = migration.substring(start, end);
        Set<String> expected = new TreeSet<>(Set.of(
                "record_id",
                "occurred_at",
                "action_code",
                "action_version",
                "actor_id",
                "actor_kind",
                "target_type",
                "target_id",
                "operation_id",
                "correlation_id",
                "schema_version",
                "metadata",
                "outcome"));
        Set<String> actual = new TreeSet<>();
        for (String line : block.split("\\R")) {
            String token = line.trim().split("\\s+")[0];
            if (expected.contains(token)) actual.add(token);
        }
        assertEquals(expected, actual);
        assertTrue(block.contains("schema_version integer NOT NULL CHECK (schema_version > 0)"));
        assertTrue(block.contains("jsonb_typeof(metadata) = 'object'"));
        assertTrue(block.contains("octet_length(metadata::text) <= 4096"));
    }

    private static final String ACTION_CODE = "identity.operator.provisioned";
    private static final List<String> APPROVED_WRITERS = List.of(
            "audit/infrastructure/persistence/JdbcAuditStore.java",
            "identity/infrastructure/persistence/JdbcAccountLifecycleAudit.java",
            "identity/infrastructure/persistence/JdbcPasswordResetAudit.java",
            "identity/infrastructure/persistence/JdbcProvisioningAudit.java",
            "identity/infrastructure/persistence/JdbcSessionRevocationAudit.java");
    private static final String CONTROL_COLUMNS =
            "INSERT INTO audit.control_plane_records (record_id, action_code, action_version, actor_id,"
                    + " actor_kind, target_type, target_id, operation_id, correlation_id, schema_version, metadata)";

    private static void assertControlColumns(String sql) {
        assertTrue(sql.contains(CONTROL_COLUMNS), "Control-plane insert column list changed");
    }

    private static int occurrences(String text, String token) {
        int count = 0;
        for (int index = text.indexOf(token); index >= 0; index = text.indexOf(token, index + token.length())) {
            count++;
        }
        return count;
    }

    private static boolean contains(Path file, String text) {
        try {
            return Files.readString(file).contains(text);
        } catch (IOException failure) {
            throw new AssertionError("Cannot read " + file, failure);
        }
    }

    private static Set<String> keys(String json) {
        Set<String> keys = new TreeSet<>();
        Matcher matcher = Pattern.compile("\"([A-Za-z][A-Za-z0-9]*)\":").matcher(json);
        while (matcher.find()) keys.add(matcher.group(1));
        return keys;
    }

    private static String normalized(List<String> statements) {
        assertEquals(1, statements.size(), "Expected exactly one statement");
        return statements.get(0).replaceAll("\\s+", " ");
    }

    private static final class Capture {
        private final List<String> statements = new ArrayList<>();
        private final Map<Integer, Object> params = new LinkedHashMap<>();
        private final int[] queryTimeout = new int[1];
        private final Connection connection;

        Capture() {
            this(true);
        }

        Capture(boolean returnedRow) {
            this.connection = (Connection) Proxy.newProxyInstance(
                    ControlPlaneAuditContractTest.class.getClassLoader(),
                    new Class<?>[] {Connection.class},
                    new ConnectionHandler(statements, params, queryTimeout, returnedRow));
        }

        Object param(int index) {
            return params.get(index);
        }

        int queryTimeout() {
            return queryTimeout[0];
        }
    }

    private record ConnectionHandler(
            List<String> statements, Map<Integer, Object> params, int[] queryTimeout, boolean returnedRow)
            implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) {
            switch (method.getName()) {
                case "prepareStatement":
                    statements.add((String) arguments[0]);
                    return Proxy.newProxyInstance(
                            ControlPlaneAuditContractTest.class.getClassLoader(),
                            new Class<?>[] {PreparedStatement.class},
                            new StatementHandler(params, queryTimeout, returnedRow));
                case "close":
                    return null;
                default:
                    throw new UnsupportedOperationException(method.getName());
            }
        }
    }

    private record StatementHandler(Map<Integer, Object> params, int[] queryTimeout, boolean returnedRow)
            implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) {
            switch (method.getName()) {
                case "setObject", "setString", "setInt" -> {
                    params.put((Integer) arguments[0], arguments[1]);
                    return null;
                }
                case "setQueryTimeout" -> {
                    queryTimeout[0] = (Integer) arguments[0];
                    return null;
                }
                case "close" -> {
                    return null;
                }
                case "executeQuery" -> {
                    return Proxy.newProxyInstance(
                            ControlPlaneAuditContractTest.class.getClassLoader(),
                            new Class<?>[] {ResultSet.class},
                            new ResultSetHandler(returnedRow));
                }
                default -> throw new UnsupportedOperationException(method.getName());
            }
        }
    }

    private static final class ResultSetHandler implements InvocationHandler {
        private final boolean returnedRow;
        private boolean consumed;

        ResultSetHandler(boolean returnedRow) {
            this.returnedRow = returnedRow;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) {
            switch (method.getName()) {
                case "next":
                    if (!returnedRow || consumed) return false;
                    consumed = true;
                    return true;
                case "close":
                    return null;
                default:
                    throw new UnsupportedOperationException(method.getName());
            }
        }
    }
}
