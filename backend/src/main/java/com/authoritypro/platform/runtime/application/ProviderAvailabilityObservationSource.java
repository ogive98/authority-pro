package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.ProviderAvailabilityObservation;
import java.util.Optional;

/**
 * Injected observation port for the bounded FND-13 projection. Implementations are provider-owned
 * fact sources; this socle wires only inert test sources and never reads live state itself.
 */
@FunctionalInterface
public interface ProviderAvailabilityObservationSource {
    Optional<ProviderAvailabilityObservation> observe(String providerId, String capabilityId);
}
