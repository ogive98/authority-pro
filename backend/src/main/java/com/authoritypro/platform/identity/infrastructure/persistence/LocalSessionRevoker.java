package com.authoritypro.platform.identity.infrastructure.persistence;

import com.authoritypro.platform.AuthorityProApplication.OperatorSessionRevocation;
import com.authoritypro.platform.AuthorityProApplication.SessionRevocationOutcome;
import com.authoritypro.platform.identity.application.AccountSessionRevocation;
import com.authoritypro.platform.identity.domain.LoginName;
import java.sql.Connection;
import java.util.UUID;

/** ServiceLoader entrypoint for `revoke-sessions-local`; the caller owns commit and rollback. */
public final class LocalSessionRevoker implements OperatorSessionRevocation {
    @Override
    public SessionRevocationOutcome revoke(Connection connection, String login) {
        var outcome = new AccountSessionRevocation(new JdbcAccountLifecycleStore(), new JdbcSessionRevocationAudit())
                .revoke(connection, LoginName.of(login), UUID.randomUUID());
        return new SessionRevocationOutcome(outcome.userId(), outcome.sessionsRevoked());
    }
}
