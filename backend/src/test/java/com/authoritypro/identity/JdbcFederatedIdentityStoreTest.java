package com.authoritypro.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.identity.application.FederatedIdentityStore.FederatedUser;
import com.authoritypro.platform.identity.application.OidcException;
import com.authoritypro.platform.identity.infrastructure.persistence.JdbcFederatedIdentityStore;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

class JdbcFederatedIdentityStoreTest {
    private static final String ISSUER = "https://control.example.test";
    private static final String SUBJECT = "subject-1";
    private static final String EMAIL = "ada@example.test";
    private static final UUID USER = UUID.fromString("11111111-2222-4333-8444-555555555555");

    private static final class FakeDatabase {
        final Map<String, Object[]> links = new HashMap<>();
        final Map<String, List<Object[]>> users = new HashMap<>();
        final Map<String, String> linkedSubjectsByUser = new HashMap<>();
        final List<String> touched = new ArrayList<>();
        final List<String> inserted = new ArrayList<>();
        final List<Integer> timeouts = new ArrayList<>();
        int connections;
        int commits;
        int rollbacks;
        int uniqueFailures;
        boolean linkOnUniqueFailure;
        boolean connectionFailure;
        boolean statementFailure;

        DataSource dataSource() {
            return (DataSource) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[] {DataSource.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getConnection" -> {
                            if (connectionFailure) throw new SQLException("connection refused");
                            connections++;
                            yield connection();
                        }
                        case "toString" -> "FakeDataSource";
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        private Connection connection() {
            return (Connection) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[] {Connection.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "setAutoCommit" -> {
                            if (args[0] != Boolean.FALSE) throw new SQLException("expected autoCommit false");
                            yield null;
                        }
                        case "commit" -> {
                            commits++;
                            yield null;
                        }
                        case "rollback" -> {
                            rollbacks++;
                            yield null;
                        }
                        case "prepareStatement" -> prepared((String) args[0]);
                        case "close" -> null;
                        case "toString" -> "FakeConnection";
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        private PreparedStatement prepared(String sql) {
            List<Object> parameters = new ArrayList<>();
            return (PreparedStatement) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[] {PreparedStatement.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "setQueryTimeout" -> {
                            timeouts.add((Integer) args[0]);
                            yield null;
                        }
                        case "setString", "setObject" -> {
                            parameters.add(args[1]);
                            yield null;
                        }
                        case "executeQuery" -> query(sql, parameters);
                        case "executeUpdate" -> update(sql, parameters);
                        case "close" -> null;
                        case "toString" -> "FakePreparedStatement";
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        private ResultSet query(String sql, List<Object> parameters) throws SQLException {
            if (statementFailure) throw new SQLException("store down", "08006");
            if (sql.contains("JOIN identity.users u ON u.user_id = o.user_id")) {
                Object[] row = links.get(parameters.get(0) + "|" + parameters.get(1));
                return resultSet(row == null ? List.<Object[]>of() : List.<Object[]>of(row));
            }
            if (sql.contains("WHERE login_normalized = ?")) {
                return resultSet(users.getOrDefault((String) parameters.get(0), List.of()));
            }
            if (sql.contains("SELECT subject FROM identity.oidc_identities WHERE issuer = ? AND user_id = ?")) {
                String subject = linkedSubjectsByUser.get(parameters.get(0) + "|" + parameters.get(1));
                return resultSet(subject == null ? List.of() : List.<Object[]>of(new Object[] {subject}));
            }
            throw new SQLException("unexpected query: " + sql);
        }

        private int update(String sql, List<Object> parameters) throws SQLException {
            if (statementFailure) throw new SQLException("store down", "08006");
            if (sql.startsWith("UPDATE identity.oidc_identities SET last_login_at")) {
                touched.add(parameters.get(0) + "|" + parameters.get(1));
                return 1;
            }
            if (sql.contains("INSERT INTO identity.oidc_identities")) {
                if (uniqueFailures > 0) {
                    uniqueFailures--;
                    if (linkOnUniqueFailure) {
                        links.put(
                                parameters.get(0) + "|" + parameters.get(1),
                                new Object[] {parameters.get(2), "Ada Operator", "active"});
                    }
                    throw new SQLException("duplicate key", "23505");
                }
                inserted.add(parameters.get(0) + "|" + parameters.get(1) + "|" + parameters.get(2) + "|"
                        + parameters.get(3));
                return 1;
            }
            throw new SQLException("unexpected update: " + sql);
        }

        private static ResultSet resultSet(List<Object[]> rows) {
            int[] index = {-1};
            return (ResultSet) Proxy.newProxyInstance(
                    JdbcFederatedIdentityStoreTest.class.getClassLoader(),
                    new Class<?>[] {ResultSet.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "next" -> ++index[0] < rows.size();
                        case "getObject" -> rows.get(index[0])[(Integer) args[0] - 1];
                        case "getString" -> (String) rows.get(index[0])[(Integer) args[0] - 1];
                        case "close" -> null;
                        case "toString" -> "FakeResultSet";
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        void link(String subject, UUID userId, String displayName, String status) {
            links.put(ISSUER + "|" + subject, new Object[] {userId, displayName, status});
            linkedSubjectsByUser.put(ISSUER + "|" + userId, subject);
        }

        void user(String email, UUID userId, String displayName, String status) {
            users.computeIfAbsent(email, key -> new ArrayList<>()).add(new Object[] {userId, displayName, status});
        }
    }

    @Test
    void resolvesAndTouchesAnExistingActiveLink() {
        FakeDatabase db = new FakeDatabase();
        db.link(SUBJECT, USER, "Ada Operator", "active");
        FederatedUser user = new JdbcFederatedIdentityStore(db.dataSource()).resolveOrLink(ISSUER, SUBJECT, EMAIL);
        assertEquals(USER, user.userId());
        assertEquals("Ada Operator", user.displayName());
        assertEquals(List.of(ISSUER + "|" + SUBJECT), db.touched);
        assertTrue(db.inserted.isEmpty());
        assertEquals(1, db.commits);
        assertEquals(0, db.rollbacks);
        assertTrue(db.timeouts.stream().allMatch(timeout -> timeout == 5));
    }

    @Test
    void refusesAnExistingLinkWhoseAccountIsNoLongerActive() {
        FakeDatabase db = new FakeDatabase();
        db.link(SUBJECT, USER, "Ada Operator", "disabled");
        OidcException refusal = assertThrows(OidcException.class, () -> new JdbcFederatedIdentityStore(db.dataSource())
                .resolveOrLink(ISSUER, SUBJECT, EMAIL));
        assertEquals(OidcException.Kind.ACCOUNT_DISABLED, refusal.kind());
        assertTrue(db.touched.isEmpty());
        assertTrue(db.inserted.isEmpty());
        assertEquals(0, db.commits);
        assertEquals(1, db.rollbacks);
    }

    @Test
    void linksAnUnknownSubjectToAnExistingActiveAccountByNormalizedEmail() {
        FakeDatabase db = new FakeDatabase();
        db.user(EMAIL, USER, "Ada Operator", "active");
        FederatedUser user = new JdbcFederatedIdentityStore(db.dataSource()).resolveOrLink(ISSUER, SUBJECT, EMAIL);
        assertEquals(USER, user.userId());
        assertEquals("Ada Operator", user.displayName());
        assertEquals(List.of(ISSUER + "|" + SUBJECT + "|" + USER + "|" + EMAIL), db.inserted);
        assertTrue(db.touched.isEmpty());
        assertEquals(1, db.commits);
        assertEquals(0, db.rollbacks);
    }

    @Test
    void neverAutoProvisionsAnUnknownEmail() {
        FakeDatabase db = new FakeDatabase();
        OidcException refusal = assertThrows(OidcException.class, () -> new JdbcFederatedIdentityStore(db.dataSource())
                .resolveOrLink(ISSUER, SUBJECT, EMAIL));
        assertEquals(OidcException.Kind.ACCOUNT_UNLINKED, refusal.kind());
        assertTrue(db.inserted.isEmpty());
        assertEquals(0, db.commits);
        assertEquals(1, db.rollbacks);
    }

    @Test
    void refusesAnInactiveOrAmbiguousLocalAccount() {
        FakeDatabase inactive = new FakeDatabase();
        inactive.user(EMAIL, USER, "Ada Operator", "disabled");
        OidcException disabled =
                assertThrows(OidcException.class, () -> new JdbcFederatedIdentityStore(inactive.dataSource())
                        .resolveOrLink(ISSUER, SUBJECT, EMAIL));
        assertEquals(OidcException.Kind.ACCOUNT_DISABLED, disabled.kind());
        assertTrue(inactive.inserted.isEmpty());
        assertEquals(1, inactive.rollbacks);
        FakeDatabase ambiguous = new FakeDatabase();
        ambiguous.user(EMAIL, USER, "Ada Operator", "active");
        ambiguous.user(EMAIL, UUID.randomUUID(), "Ada Duplicate", "active");
        OidcException conflict =
                assertThrows(OidcException.class, () -> new JdbcFederatedIdentityStore(ambiguous.dataSource())
                        .resolveOrLink(ISSUER, SUBJECT, EMAIL));
        assertEquals(OidcException.Kind.ACCOUNT_CONFLICT, conflict.kind());
        assertTrue(ambiguous.inserted.isEmpty());
        assertEquals(1, ambiguous.rollbacks);
    }

    @Test
    void refusesWhenTheLocalAccountIsAlreadyLinkedToAnotherSubject() {
        FakeDatabase db = new FakeDatabase();
        db.user(EMAIL, USER, "Ada Operator", "active");
        db.linkedSubjectsByUser.put(ISSUER + "|" + USER, "other-subject");
        OidcException refusal = assertThrows(OidcException.class, () -> new JdbcFederatedIdentityStore(db.dataSource())
                .resolveOrLink(ISSUER, SUBJECT, EMAIL));
        assertEquals(OidcException.Kind.ACCOUNT_CONFLICT, refusal.kind());
        assertTrue(db.inserted.isEmpty());
        assertEquals(1, db.rollbacks);
    }

    @Test
    void retriesOnceAfterAUniqueRaceAndResolvesThroughTheNewLink() {
        FakeDatabase db = new FakeDatabase();
        db.user(EMAIL, USER, "Ada Operator", "active");
        db.uniqueFailures = 1;
        db.linkOnUniqueFailure = true;
        FederatedUser user = new JdbcFederatedIdentityStore(db.dataSource()).resolveOrLink(ISSUER, SUBJECT, EMAIL);
        assertEquals(USER, user.userId());
        assertEquals(2, db.connections);
        assertEquals(1, db.rollbacks);
        assertEquals(1, db.commits);
        assertTrue(db.inserted.isEmpty());
        assertEquals(List.of(ISSUER + "|" + SUBJECT), db.touched);
    }

    @Test
    void refusesAConflictWhenTheUniqueRaceDoesNotConverge() {
        FakeDatabase db = new FakeDatabase();
        db.user(EMAIL, USER, "Ada Operator", "active");
        db.uniqueFailures = 5;
        OidcException refusal = assertThrows(OidcException.class, () -> new JdbcFederatedIdentityStore(db.dataSource())
                .resolveOrLink(ISSUER, SUBJECT, EMAIL));
        assertEquals(OidcException.Kind.ACCOUNT_CONFLICT, refusal.kind());
        assertEquals(2, db.connections);
        assertEquals(2, db.rollbacks);
        assertEquals(0, db.commits);
    }

    @Test
    void reportsStoreUnavailabilityForSqlFailuresAndRefusesMissingArguments() {
        FakeDatabase failing = new FakeDatabase();
        failing.statementFailure = true;
        OidcException sql = assertThrows(OidcException.class, () -> new JdbcFederatedIdentityStore(failing.dataSource())
                .resolveOrLink(ISSUER, SUBJECT, EMAIL));
        assertEquals(OidcException.Kind.STORE_UNAVAILABLE, sql.kind());
        assertEquals(1, failing.rollbacks);
        FakeDatabase refused = new FakeDatabase();
        refused.connectionFailure = true;
        OidcException connection =
                assertThrows(OidcException.class, () -> new JdbcFederatedIdentityStore(refused.dataSource())
                        .resolveOrLink(ISSUER, SUBJECT, EMAIL));
        assertEquals(OidcException.Kind.STORE_UNAVAILABLE, connection.kind());
        JdbcFederatedIdentityStore store = new JdbcFederatedIdentityStore(new FakeDatabase().dataSource());
        for (String[] invalid :
                new String[][] {{null, SUBJECT, EMAIL}, {ISSUER, null, EMAIL}, {ISSUER, SUBJECT, null}}) {
            OidcException refusedInput =
                    assertThrows(OidcException.class, () -> store.resolveOrLink(invalid[0], invalid[1], invalid[2]));
            assertEquals(OidcException.Kind.TOKEN_INVALID, refusedInput.kind());
        }
        assertEquals(
                "DATA_SOURCE_REQUIRED",
                assertThrows(IllegalArgumentException.class, () -> new JdbcFederatedIdentityStore(null))
                        .getMessage());
    }
}
