package com.authoritypro.platform.runtime.application;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
public interface WorkflowStepHandler {
    void handle(WorkflowStepContext context, Connection connection) throws SQLException;
}
