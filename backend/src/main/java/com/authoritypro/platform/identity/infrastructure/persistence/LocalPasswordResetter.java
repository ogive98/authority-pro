package com.authoritypro.platform.identity.infrastructure.persistence;

import com.authoritypro.platform.AuthorityProApplication.OperatorPasswordReset;
import com.authoritypro.platform.AuthorityProApplication.PasswordResetOutcome;
import com.authoritypro.platform.identity.application.PasswordReset;
import com.authoritypro.platform.identity.domain.LoginName;
import com.authoritypro.platform.identity.infrastructure.security.SpringPasswordHasher;
import java.sql.Connection;
import java.util.UUID;

/** ServiceLoader entrypoint for `reset-local`; the caller owns commit and rollback. */
public final class LocalPasswordResetter implements OperatorPasswordReset {
    @Override
    public PasswordResetOutcome reset(Connection connection, String login, char[] newPassword,
            char[] confirmation) {
        var outcome = new PasswordReset(new JdbcPasswordResetStore(), new SpringPasswordHasher(),
                new JdbcPasswordResetAudit())
                .reset(connection, LoginName.of(login), newPassword, confirmation, UUID.randomUUID());
        return new PasswordResetOutcome(outcome.userId(), outcome.revision(), outcome.sessionsRevoked());
    }
}
