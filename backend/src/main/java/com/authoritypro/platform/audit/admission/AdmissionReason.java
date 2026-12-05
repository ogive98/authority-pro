package com.authoritypro.platform.audit.admission;

import com.authoritypro.platform.audit.domain.AttemptReason;

/** Bounded reason codes admitted through the narrow audit export. */
public enum AdmissionReason {
    AUTHORIZATION_DENIED(AttemptReason.AUTHORIZATION_DENIED);

    private final AttemptReason domainReason;

    AdmissionReason(AttemptReason domainReason) {
        this.domainReason = domainReason;
    }

    AttemptReason domainReason() {
        return domainReason;
    }
}
