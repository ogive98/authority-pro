package com.authoritypro.platform.runtime.application;

import java.sql.Connection;
import java.sql.SQLException;

/** Consumer local effects applied on the same connection and transaction as the inbox receipt. */
@FunctionalInterface
public interface InboxEffects {
    void apply(Connection connection) throws SQLException;
}
