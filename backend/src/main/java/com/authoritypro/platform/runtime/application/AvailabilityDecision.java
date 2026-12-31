package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.AvailabilityContractType;
import com.authoritypro.platform.runtime.domain.AvailabilityException.Code;
import com.authoritypro.platform.runtime.domain.AvailabilityReason;
import com.authoritypro.platform.runtime.domain.AvailabilityRules;
import com.authoritypro.platform.runtime.domain.AvailabilityState;
import java.time.Instant;

/** Bounded availability query result; it is never executable and never grants invocation authority. */
public record AvailabilityDecision(
        String projectionVersion,
        String capabilityId,
        String contractVersion,
        AvailabilityContractType contractType,
        AvailabilityState state,
        AvailabilityReason reason,
        String providerId,
        String revision,
        Instant observedAt,
        Instant evaluatedAt,
        boolean executable) {

    public AvailabilityDecision {
        if (projectionVersion == null || projectionVersion.isBlank() || state == null || reason == null) {
            throw AvailabilityRules.invalid(Code.INVALID_PROJECTION);
        }
        if (executable) {
            throw AvailabilityRules.invalid(Code.INVALID_PROJECTION);
        }
        if (state != reason.state()) {
            throw AvailabilityRules.invalid(Code.INVALID_PROJECTION);
        }
        if (state == AvailabilityState.AVAILABLE
                && (providerId == null || revision == null || observedAt == null || evaluatedAt == null)) {
            throw AvailabilityRules.invalid(Code.INVALID_PROJECTION);
        }
    }
}
