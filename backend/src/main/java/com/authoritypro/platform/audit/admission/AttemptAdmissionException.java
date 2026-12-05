package com.authoritypro.platform.audit.admission;

/** Bounded admission failure: the caller must keep its existing fail-closed denial. */
public final class AttemptAdmissionException extends RuntimeException {
    public AttemptAdmissionException(Throwable cause) {
        super("AUDIT_ADMISSION_FAILED", cause);
    }
}
