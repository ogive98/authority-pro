package com.authoritypro.platform.runtime.application;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
public interface WorkflowAuthorization {
    boolean authorize(Connection connection, WorkflowAuthorizationRequest request) throws SQLException;
}
