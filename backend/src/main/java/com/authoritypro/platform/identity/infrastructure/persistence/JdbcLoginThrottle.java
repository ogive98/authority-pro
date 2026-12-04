package com.authoritypro.platform.identity.infrastructure.persistence;

import com.authoritypro.platform.identity.domain.LoginThrottle;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import javax.sql.DataSource;

/**
 * Durable throttle backed by the runtime datasource: the upsert is a single atomic statement, so
 * concurrent instances share one counter and a restart resumes the same window.
 */
public final class JdbcLoginThrottle implements LoginThrottle {

    private static final String READ =
            """
            SELECT failures, window_started_at
            FROM identity.login_throttle
            WHERE source = ?
            """;
    private static final String FAIL =
            """
            INSERT INTO identity.login_throttle (source, window_started_at, failures, updated_at)
            VALUES (?, ?, 1, ?)
            ON CONFLICT (source) DO UPDATE SET
                failures = CASE WHEN identity.login_throttle.window_started_at > ?
                                THEN LEAST(identity.login_throttle.failures + 1, 32767)::smallint
                                ELSE 1 END,
                window_started_at = CASE WHEN identity.login_throttle.window_started_at > ?
                                         THEN identity.login_throttle.window_started_at
                                         ELSE EXCLUDED.window_started_at END,
                updated_at = EXCLUDED.updated_at
            """;
    private static final String EVICT =
            """
            DELETE FROM identity.login_throttle
            WHERE source NOT IN (
                SELECT source FROM identity.login_throttle
                ORDER BY updated_at DESC
                LIMIT ?
            )
            """;
    private static final String FORGET = "DELETE FROM identity.login_throttle WHERE source = ?";

    private final DataSource dataSource;

    public JdbcLoginThrottle(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public boolean blocked(String source, Instant now) {
        require(source, now);
        Instant cutoff = now.minus(WINDOW);
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(READ)) {
            statement.setString(1, source);
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) return false;
                int failures = results.getInt("failures");
                Instant windowStartedAt =
                        results.getTimestamp("window_started_at").toInstant();
                return failures >= MAX_FAILURES && windowStartedAt.isAfter(cutoff);
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("THROTTLE_STORE_FAILED", failure);
        }
    }

    @Override
    public void failed(String source, Instant now) {
        require(source, now);
        Timestamp at = Timestamp.from(now);
        Timestamp cutoff = Timestamp.from(now.minus(WINDOW));
        try (Connection connection = dataSource.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(FAIL)) {
                statement.setString(1, source);
                statement.setTimestamp(2, at);
                statement.setTimestamp(3, at);
                statement.setTimestamp(4, cutoff);
                statement.setTimestamp(5, cutoff);
                statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement(EVICT)) {
                statement.setInt(1, MAX_SOURCES);
                statement.executeUpdate();
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("THROTTLE_STORE_FAILED", failure);
        }
    }

    @Override
    public void succeeded(String source) {
        if (source == null) throw new IllegalArgumentException("THROTTLE_INPUT_INVALID");
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(FORGET)) {
            statement.setString(1, source);
            statement.executeUpdate();
        } catch (SQLException failure) {
            throw new IllegalStateException("THROTTLE_STORE_FAILED", failure);
        }
    }

    private static void require(String source, Instant now) {
        if (source == null || source.isEmpty() || now == null) {
            throw new IllegalArgumentException("THROTTLE_INPUT_INVALID");
        }
    }
}
