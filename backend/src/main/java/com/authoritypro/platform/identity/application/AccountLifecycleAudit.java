package com.authoritypro.platform.identity.application;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/** Control-plane audit port for account lifecycle; implemented without an inter-module dependency. */
public interface AccountLifecycleAudit {
    void accountChanged(
            Connection connection,
            UUID operatorId,
            UUID accountId,
            String actionCode,
            String previousStatus,
            String status,
            int revision,
            int sessionsRevoked,
            UUID operationId)
            throws SQLException;
}
