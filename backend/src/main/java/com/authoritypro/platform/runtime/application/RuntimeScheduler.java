package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.OutboxPolicy;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Runtime-owned per-tenant work schedule; the only primitive that stores timer metadata. */
public interface RuntimeScheduler {
    List<UUID> dueTenants(Connection connection, Instant now, int limit) throws SQLException;

    Optional<Instant> lockDue(Connection connection, UUID tenantId, Instant now) throws SQLException;

    void register(Connection connection, UUID tenantId, Instant dueAt) throws SQLException;

    void refresh(Connection connection, UUID tenantId, OutboxPolicy policy) throws SQLException;
}
