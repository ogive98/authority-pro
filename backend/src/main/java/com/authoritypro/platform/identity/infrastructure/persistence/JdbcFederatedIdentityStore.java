package com.authoritypro.platform.identity.infrastructure.persistence;

import com.authoritypro.platform.identity.application.FederatedIdentityStore;
import com.authoritypro.platform.identity.application.OidcException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import javax.sql.DataSource;

/**
 * Links a verified Control Center subject to an existing local account. Resolution never creates
 * an account: an unknown verified email is refused, an ambiguous login is refused, and a local
 * link conflict is refused. The link is inserted in the same transaction as the lookup.
 */
public final class JdbcFederatedIdentityStore implements FederatedIdentityStore {
    private static final String FIND_LINK =
            """
            SELECT u.user_id, u.display_name, u.status
            FROM identity.oidc_identities o
            JOIN identity.users u ON u.user_id = o.user_id
            WHERE o.issuer = ? AND o.subject = ?
            """;
    private static final String TOUCH_LINK =
            "UPDATE identity.oidc_identities SET last_login_at = clock_timestamp() WHERE issuer = ? AND subject = ?";
    private static final String FIND_USER_BY_LOGIN =
            "SELECT user_id, display_name, status FROM identity.users WHERE login_normalized = ?";
    private static final String FIND_LINK_BY_USER =
            "SELECT subject FROM identity.oidc_identities WHERE issuer = ? AND user_id = ?";
    private static final String INSERT_LINK =
            """
            INSERT INTO identity.oidc_identities (issuer, subject, user_id, email_normalized, last_login_at)
            VALUES (?, ?, ?, ?, clock_timestamp())
            """;

    private final DataSource dataSource;

    public JdbcFederatedIdentityStore(DataSource dataSource) {
        if (dataSource == null) throw new IllegalArgumentException("DATA_SOURCE_REQUIRED");
        this.dataSource = dataSource;
    }

    @Override
    public FederatedUser resolveOrLink(String issuer, String subject, String normalizedEmail) {
        if (issuer == null || subject == null || normalizedEmail == null) throw OidcException.tokenInvalid();
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                return resolveOnce(issuer, subject, normalizedEmail);
            } catch (UniqueViolation race) {
                // A concurrent first login linked the same identity; resolve through the link.
            } catch (SQLException failure) {
                throw OidcException.storeUnavailable(failure);
            }
        }
        throw OidcException.accountConflict();
    }

    private FederatedUser resolveOnce(String issuer, String subject, String normalizedEmail) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                FederatedUser user = resolveInTransaction(connection, issuer, subject, normalizedEmail);
                connection.commit();
                return user;
            } catch (SQLException failure) {
                rollbackQuietly(connection);
                if ("23505".equals(failure.getSQLState())) throw new UniqueViolation();
                throw failure;
            } catch (RuntimeException refusal) {
                rollbackQuietly(connection);
                throw refusal;
            }
        }
    }

    private static FederatedUser resolveInTransaction(
            Connection connection, String issuer, String subject, String normalizedEmail) throws SQLException {
        LinkedUser linked = findLink(connection, issuer, subject);
        if (linked != null) {
            if (!linked.active()) throw OidcException.accountDisabled();
            touchLink(connection, issuer, subject);
            return new FederatedUser(linked.userId(), linked.displayName());
        }
        LinkedUser local = findUserByLogin(connection, normalizedEmail);
        if (local == null) throw OidcException.accountUnlinked();
        if (!local.active()) throw OidcException.accountDisabled();
        String existing = findLinkSubject(connection, issuer, local.userId());
        if (existing != null) throw OidcException.accountConflict();
        insertLink(connection, issuer, subject, local.userId(), normalizedEmail);
        return new FederatedUser(local.userId(), local.displayName());
    }

    private record LinkedUser(UUID userId, String displayName, boolean active) {}

    private static LinkedUser findLink(Connection connection, String issuer, String subject) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(FIND_LINK)) {
            statement.setQueryTimeout(5);
            statement.setString(1, issuer);
            statement.setString(2, subject);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return new LinkedUser(
                        result.getObject(1, UUID.class), result.getString(2), "active".equals(result.getString(3)));
            }
        }
    }

    private static void touchLink(Connection connection, String issuer, String subject) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(TOUCH_LINK)) {
            statement.setQueryTimeout(5);
            statement.setString(1, issuer);
            statement.setString(2, subject);
            statement.executeUpdate();
        }
    }

    private static LinkedUser findUserByLogin(Connection connection, String normalizedEmail) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(FIND_USER_BY_LOGIN)) {
            statement.setQueryTimeout(5);
            statement.setString(1, normalizedEmail);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                LinkedUser found = new LinkedUser(
                        result.getObject(1, UUID.class), result.getString(2), "active".equals(result.getString(3)));
                if (result.next()) throw OidcException.accountConflict();
                return found;
            }
        }
    }

    private static String findLinkSubject(Connection connection, String issuer, UUID userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(FIND_LINK_BY_USER)) {
            statement.setQueryTimeout(5);
            statement.setString(1, issuer);
            statement.setObject(2, userId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString(1) : null;
            }
        }
    }

    private static void insertLink(
            Connection connection, String issuer, String subject, UUID userId, String normalizedEmail)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_LINK)) {
            statement.setQueryTimeout(5);
            statement.setString(1, issuer);
            statement.setString(2, subject);
            statement.setObject(3, userId);
            statement.setString(4, normalizedEmail);
            statement.executeUpdate();
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // The original failure is reported; a lost rollback cannot be recovered here.
        }
    }

    private static final class UniqueViolation extends RuntimeException {
        UniqueViolation() {
            super("OIDC_LINK_RACE", null, false, false);
        }
    }
}
