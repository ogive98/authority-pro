package com.authoritypro.platform.runtime.application;

import java.sql.Connection;
import java.sql.SQLException;

/** Must check current permissions inside the command transaction before any lookup or replay. */
@FunctionalInterface
public interface CommandAuthorization {
    boolean authorize(Connection connection) throws SQLException;
}
