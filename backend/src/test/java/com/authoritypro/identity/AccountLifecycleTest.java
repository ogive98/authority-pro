package com.authoritypro.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.authoritypro.platform.identity.application.AccountLifecycle;
import com.authoritypro.platform.identity.application.AccountLifecycleAudit;
import com.authoritypro.platform.identity.application.AccountLifecycleStore;
import com.authoritypro.platform.identity.domain.LifecycleRefusedException;
import com.authoritypro.platform.identity.domain.LoginName;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountLifecycleTest {
    private static final UUID OPERATOR = UUID.randomUUID();
    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID OPERATION = UUID.randomUUID();
    private static final LoginName LOGIN = LoginName.of("operator.target");
    private static final Connection CONNECTION = (Connection) Proxy.newProxyInstance(
            AccountLifecycleTest.class.getClassLoader(),
            new Class<?>[] {Connection.class},
            (proxy, method, arguments) -> {
                throw new UnsupportedOperationException(method.getName());
            });

    private final FakeStore store = new FakeStore();
    private final FakeAudit audit = new FakeAudit();

    private AccountLifecycle service() {
        return new AccountLifecycle(store, audit);
    }

    @Test
    void disablingFlipsTheStatusPurgesSessionsAndWritesTheControlPlaneAudit() {
        store.account = Optional.of(new AccountLifecycleStore.Account(ACCOUNT, "active"));
        store.purged = 2;
        AccountLifecycle.Change change = service().setEnabled(CONNECTION, LOGIN, false, OPERATION);
        assertEquals(new AccountLifecycle.Change(ACCOUNT, 2, 2), change);
        assertEquals(List.of("operator", "account", "transition", "purge", "audit"), store.calls);
        assertEquals(ACCOUNT, audit.accountId);
        assertEquals(OPERATOR, audit.operatorId);
        assertEquals("identity.account.disabled", audit.actionCode);
        assertEquals("active", audit.previousStatus);
        assertEquals("disabled", audit.status);
        assertEquals(2, audit.revision);
        assertEquals(2, audit.sessionsRevoked);
        assertEquals(OPERATION, audit.operationId);
    }

    @Test
    void enablingUsesTheSameAtomicPathWithTheEnableActionCode() {
        store.account = Optional.of(new AccountLifecycleStore.Account(ACCOUNT, "disabled"));
        AccountLifecycle.Change change = service().setEnabled(CONNECTION, LOGIN, true, OPERATION);
        assertEquals(ACCOUNT, change.userId());
        assertEquals("identity.account.enabled", audit.actionCode);
        assertEquals("disabled", audit.previousStatus);
        assertEquals("active", audit.status);
        assertEquals(List.of("operator", "account", "transition", "purge", "audit"), store.calls);
    }

    @Test
    void aDatabaseWithoutTheOperatorGuardIsRefusedBeforeAnyRead() {
        store.operator = Optional.empty();
        assertThrows(LifecycleRefusedException.class, () -> service().setEnabled(CONNECTION, LOGIN, false, OPERATION));
        assertEquals(List.of("operator"), store.calls);
        assertNull(audit.actionCode);
    }

    @Test
    void anUnknownAccountIsRefusedWithoutTransitionOrAudit() {
        store.account = Optional.empty();
        assertThrows(LifecycleRefusedException.class, () -> service().setEnabled(CONNECTION, LOGIN, false, OPERATION));
        assertEquals(List.of("operator", "account"), store.calls);
        assertNull(audit.actionCode);
    }

    @Test
    void repeatingTheCurrentStatusIsRefusedAndWritesNothing() {
        store.account = Optional.of(new AccountLifecycleStore.Account(ACCOUNT, "disabled"));
        assertThrows(LifecycleRefusedException.class, () -> service().setEnabled(CONNECTION, LOGIN, false, OPERATION));
        assertEquals(List.of("operator", "account"), store.calls);
        assertNull(audit.actionCode);
    }

    @Test
    void aConcurrentStatusChangeThatLosesTheTransitionIsRefused() {
        store.account = Optional.of(new AccountLifecycleStore.Account(ACCOUNT, "active"));
        store.revision = Optional.empty();
        assertThrows(LifecycleRefusedException.class, () -> service().setEnabled(CONNECTION, LOGIN, false, OPERATION));
        assertEquals(List.of("operator", "account", "transition"), store.calls);
        assertNull(audit.actionCode);
    }

    @Test
    void anAuditFailureSurfacesAsTheOpaqueRefusalForTheCallerToRollback() {
        store.account = Optional.of(new AccountLifecycleStore.Account(ACCOUNT, "active"));
        AccountLifecycle failing = new AccountLifecycle(
                store,
                (connection,
                        operatorId,
                        accountId,
                        actionCode,
                        previousStatus,
                        status,
                        revision,
                        sessionsRevoked,
                        operationId) -> {
                    throw new SQLException("injected audit failure");
                });
        assertThrows(LifecycleRefusedException.class, () -> failing.setEnabled(CONNECTION, LOGIN, false, OPERATION));
        assertEquals(List.of("operator", "account", "transition", "purge"), store.calls);
    }

    @Test
    void missingArgumentsAreRefused() {
        assertThrows(LifecycleRefusedException.class, () -> service().setEnabled(null, LOGIN, false, OPERATION));
        assertThrows(LifecycleRefusedException.class, () -> service().setEnabled(CONNECTION, null, false, OPERATION));
        assertThrows(LifecycleRefusedException.class, () -> service().setEnabled(CONNECTION, LOGIN, false, null));
    }

    private final class FakeStore implements AccountLifecycleStore {
        Optional<UUID> operator = Optional.of(OPERATOR);
        Optional<Account> account = Optional.of(new Account(ACCOUNT, "active"));
        Optional<Integer> revision = Optional.of(2);
        int purged;
        final List<String> calls = new ArrayList<>();

        @Override
        public Optional<UUID> operator(Connection connection) {
            calls.add("operator");
            return operator;
        }

        @Override
        public Optional<Account> account(Connection connection, String loginNormalized) {
            calls.add("account");
            return account;
        }

        @Override
        public Optional<Integer> transition(Connection connection, UUID userId, String expected, String next) {
            calls.add("transition");
            assertEquals(ACCOUNT, userId);
            assertEquals(account.orElseThrow().status(), expected);
            return revision;
        }

        @Override
        public int purgeSessions(Connection connection, UUID userId) {
            calls.add("purge");
            assertEquals(ACCOUNT, userId);
            return purged;
        }
    }

    private final class FakeAudit implements AccountLifecycleAudit {
        UUID operatorId;
        UUID accountId;
        String actionCode;
        String previousStatus;
        String status;
        int revision;
        int sessionsRevoked;
        UUID operationId;

        @Override
        public void accountChanged(
                Connection connection,
                UUID operatorId,
                UUID accountId,
                String actionCode,
                String previousStatus,
                String status,
                int revision,
                int sessionsRevoked,
                UUID operationId) {
            store.calls.add("audit");
            this.operatorId = operatorId;
            this.accountId = accountId;
            this.actionCode = actionCode;
            this.previousStatus = previousStatus;
            this.status = status;
            this.revision = revision;
            this.sessionsRevoked = sessionsRevoked;
            this.operationId = operationId;
        }
    }
}
