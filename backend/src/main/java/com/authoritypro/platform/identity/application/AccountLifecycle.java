package com.authoritypro.platform.identity.application;

import com.authoritypro.platform.identity.domain.LifecycleRefusedException;
import com.authoritypro.platform.identity.domain.LoginName;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Administrative enable/disable of one account. The caller owns the transaction: status, forced
 * session purge and control-plane audit either commit together or roll back together.
 */
public final class AccountLifecycle {
    public static final String ACTIVE = "active";
    public static final String DISABLED = "disabled";
    static final String DISABLED_ACTION = "identity.account.disabled";
    static final String ENABLED_ACTION = "identity.account.enabled";

    private final AccountLifecycleStore store;
    private final AccountLifecycleAudit audit;

    public AccountLifecycle(AccountLifecycleStore store, AccountLifecycleAudit audit) {
        if (store == null || audit == null) throw new LifecycleRefusedException();
        this.store = store;
        this.audit = audit;
    }

    public Change setEnabled(Connection connection, LoginName login, boolean enabled, UUID operationId) {
        if (connection == null || login == null || operationId == null) throw new LifecycleRefusedException();
        String next = enabled ? ACTIVE : DISABLED;
        String action = enabled ? ENABLED_ACTION : DISABLED_ACTION;
        try {
            UUID operatorId = store.operator(connection).orElseThrow(LifecycleRefusedException::new);
            AccountLifecycleStore.Account account =
                    store.account(connection, login.value()).orElseThrow(LifecycleRefusedException::new);
            if (account.status().equals(next)) throw new LifecycleRefusedException();
            int revision = store.transition(connection, account.userId(), account.status(), next)
                    .orElseThrow(LifecycleRefusedException::new);
            int sessionsRevoked = store.purgeSessions(connection, account.userId());
            audit.accountChanged(
                    connection,
                    operatorId,
                    account.userId(),
                    action,
                    account.status(),
                    next,
                    revision,
                    sessionsRevoked,
                    operationId);
            return new Change(account.userId(), revision, sessionsRevoked);
        } catch (SQLException failure) {
            throw new LifecycleRefusedException();
        }
    }

    public record Change(UUID userId, int revision, int sessionsRevoked) {}
}
