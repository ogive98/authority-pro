package com.authoritypro.platform.identity.infrastructure.persistence;

import com.authoritypro.platform.AuthorityProApplication.AccountChange;
import com.authoritypro.platform.AuthorityProApplication.OperatorAccountLifecycle;
import com.authoritypro.platform.identity.application.AccountLifecycle;
import com.authoritypro.platform.identity.domain.LoginName;
import java.sql.Connection;
import java.util.UUID;

/** ServiceLoader entrypoint for `disable-local` and `enable-local`; the caller owns commit and rollback. */
public final class LocalAccountLifecycle implements OperatorAccountLifecycle {
    @Override
    public AccountChange setEnabled(Connection connection, String login, boolean enabled) {
        var change = new AccountLifecycle(new JdbcAccountLifecycleStore(), new JdbcAccountLifecycleAudit())
                .setEnabled(connection, LoginName.of(login), enabled, UUID.randomUUID());
        return new AccountChange(change.userId(), change.revision(), change.sessionsRevoked());
    }
}
