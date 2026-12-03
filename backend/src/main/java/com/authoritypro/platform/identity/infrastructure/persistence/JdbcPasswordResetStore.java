package com.authoritypro.platform.identity.infrastructure.persistence;

import com.authoritypro.platform.identity.application.PasswordResetStore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

/** Reset SQL. The provisioner holds only column-level reads and the closed credential update. */
public final class JdbcPasswordResetStore implements PasswordResetStore {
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
    public Optional<UUID> account(Connection connection, String loginNormalized) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT user_id FROM identity.users WHERE login_normalized = ?")) {
            statement.setQueryTimeout(5);
            statement.setString(1, loginNormalized);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(result.getObject(1, UUID.class)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<UUID> lockCredential(Connection connection, UUID userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT user_id FROM identity.password_credentials WHERE user_id = ? FOR UPDATE")) {
            statement.setQueryTimeout(5);
            statement.setObject(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(result.getObject(1, UUID.class)) : Optional.empty();
            }
        }
    }

    @Override
    public boolean replaceCredential(Connection connection, UUID userId, String passwordHash) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE identity.password_credentials SET password_hash = ?, scheme = 'bcrypt', "
                        + "changed_at = clock_timestamp() WHERE user_id = ?")) {
            statement.setQueryTimeout(5);
            statement.setString(1, passwordHash);
            statement.setObject(2, userId);
            return statement.executeUpdate() == 1;
        }
    }

    @Override
    public Optional<Integer> bumpRevision(Connection connection, UUID userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE identity.users SET authorization_revision = authorization_revision + 1 "
                        + "WHERE user_id = ? RETURNING authorization_revision")) {
            statement.setQueryTimeout(5);
            statement.setObject(1, userId);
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
