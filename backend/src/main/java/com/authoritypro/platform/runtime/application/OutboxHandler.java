package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.ClaimedOutboxDelivery;
import java.sql.Connection;
import java.sql.SQLException;

/** Consumer effect handler: must not commit, roll back or open another connection. */
@FunctionalInterface
public interface OutboxHandler {
    void handle(ClaimedOutboxDelivery delivery, Connection connection) throws SQLException;
}
