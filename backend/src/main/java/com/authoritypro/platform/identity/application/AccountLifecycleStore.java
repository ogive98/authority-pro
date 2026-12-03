package com.authoritypro.platform.identity.application;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

/** Lifecycle persistence port; every call joins the caller's operator transaction. */
public interface AccountLifecycleStore {
    Optional<UUID> operator(Connection connection) throws SQLException;

    Optional<Account> account(Connection connection, String loginNormalized) throws SQLException;

    Optional<Integer> transition(Connection connection, UUID userId, String expected, String next) throws SQLException;

    int purgeSessions(Connection connection, UUID userId) throws SQLException;

    record Account(UUID userId, String status) { }
}
