package com.authoritypro.platform.identity.application;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

/** Reset persistence port; every call joins the caller's operator transaction. */
public interface PasswordResetStore {
    Optional<UUID> operator(Connection connection) throws SQLException;

    Optional<UUID> account(Connection connection, String loginNormalized) throws SQLException;

    Optional<UUID> lockCredential(Connection connection, UUID userId) throws SQLException;

    boolean replaceCredential(Connection connection, UUID userId, String passwordHash) throws SQLException;

    Optional<Integer> bumpRevision(Connection connection, UUID userId) throws SQLException;

    int purgeSessions(Connection connection, UUID userId) throws SQLException;
}
