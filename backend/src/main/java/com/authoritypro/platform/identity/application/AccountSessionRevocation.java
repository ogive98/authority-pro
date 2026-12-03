package com.authoritypro.platform.identity.application;

import com.authoritypro.platform.identity.domain.LoginName;
import com.authoritypro.platform.identity.domain.SessionRevocationRefusedException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Operator-assisted global session revocation for one account. The caller owns the transaction:
 * session purge and control-plane audit either commit together or roll back together.
 */
public final class AccountSessionRevocation {
    private final AccountLifecycleStore store;
    private final SessionRevocationAudit audit;

    public AccountSessionRevocation(AccountLifecycleStore store, SessionRevocationAudit audit) {
        if (store == null || audit == null) throw new SessionRevocationRefusedException();
        this.store = store;
        this.audit = audit;
    }

    public Outcome revoke(Connection connection, LoginName login, UUID operationId) {
        if (connection == null || login == null || operationId == null) {
            throw new SessionRevocationRefusedException();
        }
        try {
            UUID operatorId = store.operator(connection).orElseThrow(SessionRevocationRefusedException::new);
            AccountLifecycleStore.Account account = store.account(connection, login.value())
                    .orElseThrow(SessionRevocationRefusedException::new);
            int sessionsRevoked = store.purgeSessions(connection, account.userId());
            audit.sessionsRevoked(connection, operatorId, account.userId(), sessionsRevoked, operationId);
            return new Outcome(account.userId(), sessionsRevoked);
        } catch (SQLException failure) {
            throw new SessionRevocationRefusedException();
        }
    }

    public record Outcome(UUID userId, int sessionsRevoked) { }
}
