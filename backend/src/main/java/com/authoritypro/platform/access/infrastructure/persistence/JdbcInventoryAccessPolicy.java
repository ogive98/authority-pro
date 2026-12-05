package com.authoritypro.platform.access.infrastructure.persistence;

import com.authoritypro.platform.access.application.InventoryAccessPolicy;
import com.authoritypro.platform.access.application.InventoryStoreUnavailableException;
import com.authoritypro.platform.access.domain.Permission;
import com.authoritypro.platform.access.domain.PermissionEvaluator;
import com.authoritypro.platform.audit.admission.AdmissionReason;
import com.authoritypro.platform.audit.admission.AttemptAdmission;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;
import javax.sql.DataSource;

/**
 * Resolves {@code platform.inventory.read} from the database-loaded catalogue and active assignments.
 * A denial is admitted through the narrow audit export in the same transaction; any read or
 * record failure fails closed as unavailable, never as granted.
 */
public final class JdbcInventoryAccessPolicy implements InventoryAccessPolicy {
    private static final String SOURCE_CLASS = "inventory";

    private final DataSource dataSource;
    private final AttemptAdmission admission;
    private final JdbcAuthorizationCatalog catalog = new JdbcAuthorizationCatalog();

    public JdbcInventoryAccessPolicy(DataSource dataSource, AttemptAdmission admission) {
        if (dataSource == null || admission == null) throw new IllegalArgumentException("DATA_SOURCE_REQUIRED");
        this.dataSource = dataSource;
        this.admission = admission;
    }

    @Override
    public Decision decide(UUID userId) {
        if (userId == null) throw new InventoryStoreUnavailableException();
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                installUserContext(connection, userId);
                PermissionEvaluator evaluator = new PermissionEvaluator(catalog.catalogue(connection));
                boolean granted = evaluator.anyAllows(
                        catalog.assignments(connection, userId), Permission.PLATFORM_INVENTORY_READ);
                if (!granted) {
                    admission.admit(connection, AdmissionReason.AUTHORIZATION_DENIED, null, SOURCE_CLASS);
                }
                connection.commit();
                return granted ? Decision.GRANTED : Decision.DENIED;
            } catch (SQLException | RuntimeException failure) {
                rollbackQuietly(connection);
                throw new InventoryStoreUnavailableException();
            }
        } catch (SQLException failure) {
            throw new InventoryStoreUnavailableException();
        }
    }

    private static void installUserContext(Connection connection, UUID userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT set_config('app.user_id', ?, true)")) {
            statement.setQueryTimeout(5);
            statement.setString(1, userId.toString());
            statement.execute();
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // The original failure is reported; a lost rollback cannot be recovered here.
        }
    }
}
