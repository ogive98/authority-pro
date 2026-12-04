package com.authoritypro.platform.identity.application;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/** Control-plane audit port for credential reset; implemented without an inter-module dependency. */
public interface PasswordResetAudit {
    void credentialReset(
            Connection connection, UUID operatorId, UUID accountId, int revision, int sessionsRevoked, UUID operationId)
            throws SQLException;
}
