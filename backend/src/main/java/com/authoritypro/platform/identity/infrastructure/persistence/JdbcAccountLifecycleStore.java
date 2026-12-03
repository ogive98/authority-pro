package com.authoritypro.platform.identity.infrastructure.persistence;

import com.authoritypro.platform.identity.application.AccountLifecycleStore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

/** Lifecycle SQL. The provisioner holds only column-level reads and the session purge grant. */
public final class JdbcAccountLifecycleStore implements AccountLifecycleStore {
    @Override
    public Optional<UUID> operator(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT operator_user_id FROM identity.provisioning_guard")) {
            statement.setQueryTimeout(5);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(result.getObject(1, UUID.class)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<Account> account(Connection connection, String loginNormalized) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT user_id, status FROM identity.users WHERE login_normalized = ?")) {
            statement.setQueryTimeout(5);
            statement.setString(1, loginNormalized);
            try (ResultSet result = statement.executeQuery()) {
                return result.next()
                        ? Optional.of(new Account(result.getObject(1, UUID.class), result.getString(2)))
                        : Optional.empty();
            }
        }
    }

    @Override
    public Optional<Integer> transition(Connection connection, UUID userId, String expected, String next)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE identity.users SET status = ?, authorization_revision = authorization_revision + 1 "
                        + "WHERE user_id = ? AND status = ? RETURNING authorization_revision")) {
            statement.setQueryTimeout(5);
            statement.setString(1, next);
            statement.setObject(2, userId);
            statement.setString(3, expected);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(result.getInt(1)) : Optional.empty();
            }
        }
    }

    @Override
    public int purgeSessions(Connection connection, UUID userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM identity.spring_session WHERE principal_name = ?")) {
            statement.setQueryTimeout(5);
            statement.setString(1, userId.toString());
            return statement.executeUpdate();
        }
    }
}
