package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.CommandResult;
import java.sql.Connection;
import java.sql.SQLException;

/** Writes command effects, critical audit and any publication on the idempotency transaction. */
@FunctionalInterface
public interface CommandEffects {
    CommandResult apply(Connection connection) throws SQLException;
}
