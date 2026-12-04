package com.authoritypro.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.identity.domain.LoginThrottle;
import com.authoritypro.platform.identity.infrastructure.persistence.JdbcLoginThrottle;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Durable-throttle qualification against a disposable database that already carries V1–V6.
 * Not discovered by default runs; invoked with THROTTLE_DATABASE_URL/USER/PASSWORD.
 */
@EnabledIfEnvironmentVariable(named = "THROTTLE_DATABASE_URL", matches = ".+")
class JdbcLoginThrottleQualification {

    private static final String URL = System.getenv("THROTTLE_DATABASE_URL");
    private static final String USER = System.getenv("THROTTLE_DATABASE_USER");
    private static final String PASSWORD = System.getenv("THROTTLE_DATABASE_PASSWORD");

    @Test
    void countsFailuresDurablyAndRecoversAfterTheWindow() throws Exception {
        LoginThrottle first = throttle();
        LoginThrottle second = throttle();
        String source = "qualification-window";
        Instant start = Instant.now();
        try {
            forget(source);
            for (int attempt = 1; attempt <= LoginThrottle.MAX_FAILURES; attempt++) {
                assertFalse(first.blocked(source, start), "attempt " + attempt + " must be admitted");
                first.failed(source, start);
            }
            assertTrue(first.blocked(source, start.plusSeconds(1)), "the source is blocked");
            assertTrue(second.blocked(source, start.plusSeconds(1)), "a second instance shares the counter");
            assertFalse(first.blocked(source, start.plus(LoginThrottle.WINDOW).plusSeconds(1)), "the window ages out");
            first.failed(source, start.plus(LoginThrottle.WINDOW).plusSeconds(2));
            assertEquals(1, failures(source), "a failure after the window restarts the count");
            first.succeeded(source);
            assertFalse(first.blocked(source, start.plusSeconds(3)));
            assertEquals(0, failures(source), "a success forgets the source");
        } finally {
            forget(source);
        }
    }

    @Test
    void boundsTheTableToTheNewestSources() throws Exception {
        LoginThrottle throttle = throttle();
        try (Connection connection = DriverManager.getConnection(URL, USER, PASSWORD);
                Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM identity.login_throttle");
            statement.executeUpdate(
                    """
                    INSERT INTO identity.login_throttle (source, window_started_at, failures, updated_at)
                    SELECT 'bulk-' || g, now(), 1, now() - (interval '1 second' * g)
                    FROM generate_series(1, 1030) g
                    """);
            throttle.failed("newest-source", Instant.now());
            assertEquals(LoginThrottle.MAX_SOURCES, count(statement, "SELECT count(*) FROM identity.login_throttle"));
            assertEquals(
                    0, count(statement, "SELECT count(*) FROM identity.login_throttle WHERE source = 'bulk-1030'"));
            assertEquals(1, count(statement, "SELECT count(*) FROM identity.login_throttle WHERE source = 'bulk-1'"));
        } finally {
            forget(null);
        }
    }

    @Test
    void rejectsIncompleteInput() {
        LoginThrottle throttle = throttle();
        assertThrows(IllegalArgumentException.class, () -> throttle.blocked(null, Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> throttle.failed("source", null));
        assertThrows(IllegalArgumentException.class, () -> throttle.succeeded(null));
    }

    private static LoginThrottle throttle() {
        return new JdbcLoginThrottle(new DriverManagerDataSource(URL, USER, PASSWORD));
    }

    private static long failures(String source) throws SQLException {
        try (Connection connection = DriverManager.getConnection(URL, USER, PASSWORD);
                var statement =
                        connection.prepareStatement("SELECT failures FROM identity.login_throttle WHERE source = ?")) {
            statement.setString(1, source);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? rows.getLong(1) : 0;
            }
        }
    }

    private static long count(Statement statement, String sql) throws SQLException {
        try (ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getLong(1);
        }
    }

    private static void forget(String source) throws SQLException {
        try (Connection connection = DriverManager.getConnection(URL, USER, PASSWORD);
                var statement = connection.prepareStatement(
                        source == null
                                ? "DELETE FROM identity.login_throttle"
                                : "DELETE FROM identity.login_throttle WHERE source = ?")) {
            if (source != null) statement.setString(1, source);
            statement.executeUpdate();
        }
    }
}
