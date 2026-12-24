package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.OutboxMessage;
import java.sql.Connection;
import java.time.Instant;
import java.util.UUID;

/**
 * Appends publication intent on the caller's already-authorized transaction and connection.
 * Callers write their state and critical audit evidence in that same transaction.
 */
public interface OutboxPublisher {
    PublicationReceipt publish(Connection connection, UUID tenantId, OutboxMessage message, Instant now);
}
