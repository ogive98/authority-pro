package com.authoritypro.identity;

import com.authoritypro.platform.identity.application.AccountLifecycleStore;
import com.authoritypro.platform.identity.application.AccountSessionRevocation;
import com.authoritypro.platform.identity.application.SessionRevocationAudit;
import com.authoritypro.platform.identity.domain.LoginName;
import com.authoritypro.platform.identity.domain.SessionRevocationRefusedException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SessionRevocationTest {
    private static final UUID OPERATOR = UUID.randomUUID();
    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID OPERATION = UUID.randomUUID();
    private static final LoginName LOGIN = LoginName.of("operator.target");
    private static final Connection CONNECTION = (Connection) Proxy.newProxyInstance(
            SessionRevocationTest.class.getClassLoader(), new Class<?>[]{Connection.class},
            (proxy, method, arguments) -> {
                throw new UnsupportedOperationException(method.getName());
            });

    private final FakeStore store = new FakeStore();
    private final FakeAudit audit = new FakeAudit();

    private AccountSessionRevocation service() {
        return new AccountSessionRevocation(store, audit);
    }

    @Test
    void revokingPurgesEverySessionAndWritesTheControlPlaneAudit() {
        store.purged = 3;
        AccountSessionRevocation.Outcome outcome = service().revoke(CONNECTION, LOGIN, OPERATION);
        assertEquals(new AccountSessionRevocation.Outcome(ACCOUNT, 3), outcome);
        assertEquals(List.of("operator", "account", "purge", "audit"), store.calls);
        assertEquals(OPERATOR, audit.operatorId);
        assertEquals(ACCOUNT, audit.subjectId);
        assertEquals(3, audit.sessionsRevoked);
        assertEquals(OPERATION, audit.operationId);
    }

    @Test
    void anAccountWithoutSessionsIsStillAuditedAsAZeroCount() {
        store.purged = 0;
        assertEquals(new AccountSessionRevocation.Outcome(ACCOUNT, 0),
                service().revoke(CONNECTION, LOGIN, OPERATION));
        assertEquals(List.of("operator", "account", "purge", "audit"), store.calls);
        assertEquals(0, audit.sessionsRevoked);
    }

    @Test
    void aDatabaseWithoutTheOperatorGuardIsRefusedBeforeAnyAccountRead() {
        store.operator = Optional.empty();
        assertThrows(SessionRevocationRefusedException.class,
                () -> service().revoke(CONNECTION, LOGIN, OPERATION));
        assertEquals(List.of("operator"), store.calls);
        assertNull(audit.subjectId);
    }

    @Test
    void anUnknownAccountIsRefusedWithoutPurgingOrAuditing() {
        store.account = Optional.empty();
        assertThrows(SessionRevocationRefusedException.class,
                () -> service().revoke(CONNECTION, LOGIN, OPERATION));
        assertEquals(List.of("operator", "account"), store.calls);
        assertNull(audit.subjectId);
    }

    @Test
    void aPurgeFailureSurfacesAsTheOpaqueRefusalForTheCallerToRollback() {
        store.purgeFailure = new SQLException("injected purge failure");
        assertThrows(SessionRevocationRefusedException.class,
                () -> service().revoke(CONNECTION, LOGIN, OPERATION));
        assertEquals(List.of("operator", "account", "purge"), store.calls);
        assertNull(audit.subjectId);
    }

    @Test
    void anAuditFailureSurfacesAsTheOpaqueRefusalForTheCallerToRollback() {
        AccountSessionRevocation failing = new AccountSessionRevocation(store,
                (connection, operatorId, subjectId, sessionsRevoked, operationId) -> {
                    throw new SQLException("injected audit failure");
                });
        assertThrows(SessionRevocationRefusedException.class,
                () -> failing.revoke(CONNECTION, LOGIN, OPERATION));
        assertEquals(List.of("operator", "account", "purge"), store.calls);
    }

    @Test
    void missingArgumentsAndCollaboratorsAreRefused() {
        assertThrows(SessionRevocationRefusedException.class,
                () -> service().revoke(null, LOGIN, OPERATION));
        assertThrows(SessionRevocationRefusedException.class,
                () -> service().revoke(CONNECTION, null, OPERATION));
        assertThrows(SessionRevocationRefusedException.class,
                () -> service().revoke(CONNECTION, LOGIN, null));
        assertThrows(SessionRevocationRefusedException.class, () -> new AccountSessionRevocation(null, audit));
        assertThrows(SessionRevocationRefusedException.class, () -> new AccountSessionRevocation(store, null));
    }

    private final class FakeStore implements AccountLifecycleStore {
        Optional<UUID> operator = Optional.of(OPERATOR);
        Optional<Account> account = Optional.of(new Account(ACCOUNT, "active"));
        int purged = 1;
        SQLException purgeFailure;
        final List<String> calls = new ArrayList<>();

        @Override
        public Optional<UUID> operator(Connection connection) {
            calls.add("operator");
            return operator;
        }

        @Override
        public Optional<Account> account(Connection connection, String loginNormalized) {
            calls.add("account");
            assertEquals(LOGIN.value(), loginNormalized);
            return account;
        }

        @Override
        public Optional<Integer> transition(Connection connection, UUID userId, String expected, String next) {
            throw new UnsupportedOperationException("transition");
        }

        @Override
        public int purgeSessions(Connection connection, UUID userId) throws SQLException {
            calls.add("purge");
            assertEquals(ACCOUNT, userId);
            if (purgeFailure != null) throw purgeFailure;
            return purged;
        }
    }

    private final class FakeAudit implements SessionRevocationAudit {
        UUID operatorId;
        UUID subjectId;
        int sessionsRevoked;
        UUID operationId;

        @Override
        public void sessionsRevoked(Connection connection, UUID operatorId, UUID subjectId, int sessionsRevoked,
                UUID operationId) {
            store.calls.add("audit");
            this.operatorId = operatorId;
            this.subjectId = subjectId;
            this.sessionsRevoked = sessionsRevoked;
            this.operationId = operationId;
        }
    }
}
