package com.authoritypro.identity;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.authoritypro.platform.identity.application.PasswordHasher;
import com.authoritypro.platform.identity.application.PasswordReset;
import com.authoritypro.platform.identity.application.PasswordResetAudit;
import com.authoritypro.platform.identity.application.PasswordResetStore;
import com.authoritypro.platform.identity.domain.LoginName;
import com.authoritypro.platform.identity.domain.PasswordResetRefusedException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PasswordResetTest {
    private static final UUID OPERATOR = UUID.randomUUID();
    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID OPERATION = UUID.randomUUID();
    private static final LoginName LOGIN = LoginName.of("operator.target");
    private static final char[] NEW_PASSWORD = "reset-qualification-secret".toCharArray();
    private static final Connection CONNECTION = (Connection) Proxy.newProxyInstance(
            PasswordResetTest.class.getClassLoader(), new Class<?>[] {Connection.class}, (proxy, method, arguments) -> {
                throw new UnsupportedOperationException(method.getName());
            });

    private final FakeStore store = new FakeStore();
    private final FakeHasher hasher = new FakeHasher();
    private final FakeAudit audit = new FakeAudit();

    private PasswordReset service() {
        return new PasswordReset(store, hasher, audit);
    }

    @Test
    void replacingTheCredentialBumpsTheRevisionPurgesSessionsAndAuditsWithoutSecrets() {
        PasswordReset.Outcome outcome = service().reset(CONNECTION, LOGIN, NEW_PASSWORD, NEW_PASSWORD, OPERATION);
        assertEquals(new PasswordReset.Outcome(ACCOUNT, 3, 2), outcome);
        assertEquals(
                List.of("operator", "account", "lock", "hash", "replace", "revision", "purge", "audit"), store.calls);
        assertArrayEquals(NEW_PASSWORD, hasher.observed);
        assertEquals("HASHED$2", store.passwordHash);
        assertEquals(OPERATOR, audit.operatorId);
        assertEquals(ACCOUNT, audit.accountId);
        assertEquals(3, audit.revision);
        assertEquals(2, audit.sessionsRevoked);
        assertEquals(OPERATION, audit.operationId);
    }

    @Test
    void aConfirmationMismatchIsRefusedBeforeAnyReadOrHash() {
        char[] different = "another-qualification-secret".toCharArray();
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, LOGIN, NEW_PASSWORD, different, OPERATION));
        assertEquals(List.of(), store.calls);
        assertNull(hasher.observed);
        assertNull(audit.operatorId);
    }

    @Test
    void anEmptyPasswordIsRefusedWithoutAnyStoreCall() {
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, LOGIN, new char[0], new char[0], OPERATION));
        assertEquals(List.of(), store.calls);
        assertNull(audit.operatorId);
    }

    @Test
    void aDatabaseWithoutTheOperatorGuardIsRefusedBeforeAnyAccountRead() {
        store.operator = Optional.empty();
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, LOGIN, NEW_PASSWORD, NEW_PASSWORD, OPERATION));
        assertEquals(List.of("operator"), store.calls);
        assertNull(audit.operatorId);
    }

    @Test
    void anUnknownAccountIsRefusedWithoutLockingOrHashing() {
        store.account = Optional.empty();
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, LOGIN, NEW_PASSWORD, NEW_PASSWORD, OPERATION));
        assertEquals(List.of("operator", "account"), store.calls);
        assertNull(hasher.observed);
        assertNull(audit.operatorId);
    }

    @Test
    void aMissingCredentialRowIsRefusedBeforeHashing() {
        store.locked = Optional.empty();
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, LOGIN, NEW_PASSWORD, NEW_PASSWORD, OPERATION));
        assertEquals(List.of("operator", "account", "lock"), store.calls);
        assertNull(hasher.observed);
    }

    @Test
    void aCredentialUpdateThatLosesTheRowIsRefused() {
        store.replaced = false;
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, LOGIN, NEW_PASSWORD, NEW_PASSWORD, OPERATION));
        assertEquals(List.of("operator", "account", "lock", "hash", "replace"), store.calls);
        assertNull(audit.operatorId);
    }

    @Test
    void aConcurrentRevisionChangeThatLosesTheBumpIsRefused() {
        store.revision = Optional.empty();
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, LOGIN, NEW_PASSWORD, NEW_PASSWORD, OPERATION));
        assertEquals(List.of("operator", "account", "lock", "hash", "replace", "revision"), store.calls);
        assertNull(audit.operatorId);
    }

    @Test
    void aHasherFailureSurfacesAsTheOpaqueRefusalBeforeAnyWrite() {
        hasher.failure = new IllegalArgumentException("injected");
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, LOGIN, NEW_PASSWORD, NEW_PASSWORD, OPERATION));
        assertEquals(List.of("operator", "account", "lock", "hash"), store.calls);
        assertNull(audit.operatorId);
    }

    @Test
    void anAuditFailureSurfacesAsTheOpaqueRefusalForTheCallerToRollback() {
        PasswordReset failing = new PasswordReset(
                store, hasher, (connection, operatorId, accountId, revision, sessionsRevoked, operationId) -> {
                    throw new SQLException("injected audit failure");
                });
        assertThrows(
                PasswordResetRefusedException.class,
                () -> failing.reset(CONNECTION, LOGIN, NEW_PASSWORD, NEW_PASSWORD, OPERATION));
        assertEquals(List.of("operator", "account", "lock", "hash", "replace", "revision", "purge"), store.calls);
    }

    @Test
    void missingArgumentsAndCollaboratorsAreRefused() {
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(null, LOGIN, NEW_PASSWORD, NEW_PASSWORD, OPERATION));
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, null, NEW_PASSWORD, NEW_PASSWORD, OPERATION));
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, LOGIN, null, NEW_PASSWORD, OPERATION));
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, LOGIN, NEW_PASSWORD, null, OPERATION));
        assertThrows(PasswordResetRefusedException.class, () -> service()
                .reset(CONNECTION, LOGIN, NEW_PASSWORD, NEW_PASSWORD, null));
        assertThrows(PasswordResetRefusedException.class, () -> new PasswordReset(null, hasher, audit));
        assertThrows(PasswordResetRefusedException.class, () -> new PasswordReset(store, null, audit));
        assertThrows(PasswordResetRefusedException.class, () -> new PasswordReset(store, hasher, null));
    }

    private final class FakeStore implements PasswordResetStore {
        Optional<UUID> operator = Optional.of(OPERATOR);
        Optional<UUID> account = Optional.of(ACCOUNT);
        Optional<UUID> locked = Optional.of(ACCOUNT);
        boolean replaced = true;
        Optional<Integer> revision = Optional.of(3);
        int purged = 2;
        String passwordHash;
        final List<String> calls = new ArrayList<>();

        @Override
        public Optional<UUID> operator(Connection connection) {
            calls.add("operator");
            return operator;
        }

        @Override
        public Optional<UUID> account(Connection connection, String loginNormalized) {
            calls.add("account");
            assertEquals(LOGIN.value(), loginNormalized);
            return account;
        }

        @Override
        public Optional<UUID> lockCredential(Connection connection, UUID userId) {
            calls.add("lock");
            assertEquals(ACCOUNT, userId);
            return locked;
        }

        @Override
        public boolean replaceCredential(Connection connection, UUID userId, String passwordHash) {
            calls.add("replace");
            assertEquals(ACCOUNT, userId);
            this.passwordHash = passwordHash;
            return replaced;
        }

        @Override
        public Optional<Integer> bumpRevision(Connection connection, UUID userId) {
            calls.add("revision");
            assertEquals(ACCOUNT, userId);
            return revision;
        }

        @Override
        public int purgeSessions(Connection connection, UUID userId) {
            calls.add("purge");
            assertEquals(ACCOUNT, userId);
            return purged;
        }
    }

    private final class FakeHasher implements PasswordHasher {
        char[] observed;
        RuntimeException failure;

        @Override
        public String encode(char[] rawPassword) {
            store.calls.add("hash");
            observed = rawPassword.clone();
            if (failure != null) throw failure;
            return "HASHED$2";
        }
    }

    private final class FakeAudit implements PasswordResetAudit {
        UUID operatorId;
        UUID accountId;
        int revision;
        int sessionsRevoked;
        UUID operationId;

        @Override
        public void credentialReset(
                Connection connection,
                UUID operatorId,
                UUID accountId,
                int revision,
                int sessionsRevoked,
                UUID operationId) {
            store.calls.add("audit");
            this.operatorId = operatorId;
            this.accountId = accountId;
            this.revision = revision;
            this.sessionsRevoked = sessionsRevoked;
            this.operationId = operationId;
        }
    }
}
