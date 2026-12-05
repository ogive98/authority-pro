package com.authoritypro.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.authoritypro.platform.audit.admission.AdmissionDecision;
import com.authoritypro.platform.audit.admission.AdmissionReason;
import com.authoritypro.platform.audit.admission.AttemptAdmission;
import com.authoritypro.platform.audit.admission.AttemptAdmissionException;
import com.authoritypro.platform.audit.application.AuditStore;
import com.authoritypro.platform.audit.domain.AuditErrorCode;
import com.authoritypro.platform.audit.domain.AuditRejectedException;
import com.authoritypro.platform.audit.domain.FailedAttemptLimiter;
import java.sql.Connection;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AttemptAdmissionTest {

    @Test
    void admittedAttemptIsRecordedInTheCallerTransaction() {
        AuditStore store = mock(AuditStore.class);
        Connection connection = mock(Connection.class);
        AttemptAdmission admission =
                new AttemptAdmission(new FailedAttemptLimiter(20, 600, 2000, Clock.systemUTC()), store);
        UUID correlation = UUID.randomUUID();

        assertEquals(
                AdmissionDecision.ADMITTED,
                admission.admit(connection, AdmissionReason.AUTHORIZATION_DENIED, correlation, "inventory"));
        verify(store)
                .recordFailedAttempt(
                        eq(connection),
                        argThat(attempt -> attempt.reason().code().equals("authorization_denied")
                                && correlation.equals(attempt.correlationId())
                                && attempt.sourceClass().equals("inventory")));
    }

    @Test
    void suppressedAttemptWritesNoRowAndKeepsTheQueueEmpty() {
        AuditStore store = mock(AuditStore.class);
        Connection connection = mock(Connection.class);
        FailedAttemptLimiter limiter = new FailedAttemptLimiter(1, 600, 2000, Clock.systemUTC());
        AttemptAdmission admission = new AttemptAdmission(limiter, store);

        assertEquals(
                AdmissionDecision.ADMITTED,
                admission.admit(connection, AdmissionReason.AUTHORIZATION_DENIED, null, "audit"));
        assertEquals(
                AdmissionDecision.SUPPRESSED,
                admission.admit(connection, AdmissionReason.AUTHORIZATION_DENIED, null, "audit"));
        verify(store, times(1)).recordFailedAttempt(eq(connection), argThat(attempt -> attempt.sourceClass()
                .equals("audit")));
        assertEquals(0, limiter.queued());
        assertEquals(1L, limiter.suppressedTotal());
    }

    @Test
    void storeFailureBecomesABoundedAdmissionFailure() {
        AuditStore store = mock(AuditStore.class);
        Connection connection = mock(Connection.class);
        when(store.recordFailedAttempt(eq(connection), argThat(attempt -> attempt != null)))
                .thenThrow(new AuditRejectedException(AuditErrorCode.AUDIT_PERSISTENCE_FAILED));
        AttemptAdmission admission =
                new AttemptAdmission(new FailedAttemptLimiter(20, 600, 2000, Clock.systemUTC()), store);

        AttemptAdmissionException failure = assertThrows(
                AttemptAdmissionException.class,
                () -> admission.admit(connection, AdmissionReason.AUTHORIZATION_DENIED, null, "inventory"));
        assertEquals("AUDIT_ADMISSION_FAILED", failure.getMessage());
        assertTrue(failure.getCause() instanceof AuditRejectedException);
    }

    @Test
    void malformedAdmissionRequestsAreRefusedBeforeAnyWrite() {
        AuditStore store = mock(AuditStore.class);
        Connection connection = mock(Connection.class);
        AttemptAdmission admission =
                new AttemptAdmission(new FailedAttemptLimiter(20, 600, 2000, Clock.systemUTC()), store);

        assertThrows(
                IllegalArgumentException.class,
                () -> admission.admit(null, AdmissionReason.AUTHORIZATION_DENIED, null, "inventory"));
        assertThrows(IllegalArgumentException.class, () -> admission.admit(connection, null, null, "inventory"));
        assertThrows(
                IllegalArgumentException.class,
                () -> admission.admit(connection, AdmissionReason.AUTHORIZATION_DENIED, null, "bad source!"));
        assertThrows(
                IllegalArgumentException.class,
                () -> admission.admit(connection, AdmissionReason.AUTHORIZATION_DENIED, null, null));
        verifyNoInteractions(store);
    }
}
