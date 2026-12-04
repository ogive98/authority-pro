package com.authoritypro.platform.identity.application;

import com.authoritypro.platform.identity.domain.LoginName;
import com.authoritypro.platform.identity.domain.PasswordResetRefusedException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.UUID;

/**
 * Operator-assisted credential replacement. The caller owns the transaction: hash, revision,
 * forced session purge and control-plane audit either commit together or roll back together.
 */
public final class PasswordReset {
    private final PasswordResetStore store;
    private final PasswordHasher hasher;
    private final PasswordResetAudit audit;

    public PasswordReset(PasswordResetStore store, PasswordHasher hasher, PasswordResetAudit audit) {
        if (store == null || hasher == null || audit == null) throw new PasswordResetRefusedException();
        this.store = store;
        this.hasher = hasher;
        this.audit = audit;
    }

    public Outcome reset(
            Connection connection, LoginName login, char[] newPassword, char[] confirmation, UUID operationId) {
        if (connection == null
                || login == null
                || operationId == null
                || newPassword == null
                || confirmation == null
                || newPassword.length == 0
                || !Arrays.equals(newPassword, confirmation)) {
            throw new PasswordResetRefusedException();
        }
        try {
            UUID operatorId = store.operator(connection).orElseThrow(PasswordResetRefusedException::new);
            UUID userId = store.account(connection, login.value()).orElseThrow(PasswordResetRefusedException::new);
            store.lockCredential(connection, userId).orElseThrow(PasswordResetRefusedException::new);
            String passwordHash;
            try {
                passwordHash = hasher.encode(newPassword);
            } catch (RuntimeException failure) {
                throw new PasswordResetRefusedException();
            }
            if (passwordHash == null || !store.replaceCredential(connection, userId, passwordHash)) {
                throw new PasswordResetRefusedException();
            }
            int revision = store.bumpRevision(connection, userId).orElseThrow(PasswordResetRefusedException::new);
            int sessionsRevoked = store.purgeSessions(connection, userId);
            audit.credentialReset(connection, operatorId, userId, revision, sessionsRevoked, operationId);
            return new Outcome(userId, revision, sessionsRevoked);
        } catch (SQLException failure) {
            throw new PasswordResetRefusedException();
        }
    }

    public record Outcome(UUID userId, int revision, int sessionsRevoked) {}
}
