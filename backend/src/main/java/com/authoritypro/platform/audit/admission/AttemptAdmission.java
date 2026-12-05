package com.authoritypro.platform.audit.admission;

import com.authoritypro.platform.audit.application.AuditStore;
import com.authoritypro.platform.audit.domain.FailedAttempt;
import com.authoritypro.platform.audit.domain.FailedAttemptLimiter;
import java.sql.Connection;
import java.util.UUID;

/**
 * Synchronous admission for denied authorization attempts. The caller owns and closes the
 * connection; recorded rows share its transaction. Suppressed attempts write nothing.
 */
public final class AttemptAdmission {
    private final FailedAttemptLimiter limiter;
    private final AuditStore store;

    public AttemptAdmission(FailedAttemptLimiter limiter, AuditStore store) {
        if (limiter == null || store == null) throw new IllegalArgumentException("AUDIT_ADMISSION_INVALID");
        this.limiter = limiter;
        this.store = store;
    }

    public AdmissionDecision admit(
            Connection connection, AdmissionReason reason, UUID correlationId, String sourceClass) {
        if (connection == null || reason == null) throw new IllegalArgumentException("AUDIT_ADMISSION_INVALID");
        FailedAttempt attempt = new FailedAttempt(reason.domainReason(), correlationId, sourceClass);
        if (!limiter.admit(attempt)) return AdmissionDecision.SUPPRESSED;
        try {
            store.recordFailedAttempt(connection, attempt);
        } catch (RuntimeException failure) {
            throw new AttemptAdmissionException(failure);
        }
        return AdmissionDecision.ADMITTED;
    }
}
