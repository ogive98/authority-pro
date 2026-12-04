package com.authoritypro.platform.identity.application;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/** Control-plane audit port for operator-issued global session revocation. */
public interface SessionRevocationAudit {
    void sessionsRevoked(Connection connection, UUID operatorId, UUID subjectId, int sessionsRevoked, UUID operationId)
            throws SQLException;
}
