package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.ContractDescriptor;
import com.authoritypro.platform.runtime.domain.ContractEngineException;
import com.authoritypro.platform.runtime.domain.ContractRules;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Runtime-owned contract catalogue and dispatch metadata only. Registration is explicit and
 * build-time validated: no classpath scanning, no reflection, no generic dispatcher.
 */
public final class ContractCatalogue {
    private final Set<String> declaredProviders;
    private final Map<String, ContractRegistration> registrations;

    private ContractCatalogue(Set<String> declaredProviders, Map<String, ContractRegistration> registrations) {
        this.declaredProviders = declaredProviders;
        this.registrations = registrations;
    }

    public static ContractCatalogue of(Set<String> declaredProviders, List<ContractRegistration> registrations) {
        if (declaredProviders == null || registrations == null) {
            throw ContractRules.invalid();
        }
        Set<String> providers = new TreeSet<>();
        for (String provider : declaredProviders) {
            providers.add(ContractRules.requireToken(provider));
        }
        Map<String, ContractRegistration> byKey = new LinkedHashMap<>();
        for (ContractRegistration registration : registrations) {
            if (registration == null) {
                throw ContractRules.invalid();
            }
            ContractDescriptor descriptor = registration.descriptor();
            if (!providers.contains(descriptor.provider())) {
                throw new ContractEngineException(ContractEngineException.Code.UNDECLARED_PROVIDER);
            }
            if (byKey.putIfAbsent(descriptor.key(), registration) != null) {
                throw new ContractEngineException(ContractEngineException.Code.DUPLICATE_CONTRACT);
            }
        }
        return new ContractCatalogue(Set.copyOf(providers), Map.copyOf(byKey));
    }

    public ContractRegistration require(ContractDescriptor descriptor) {
        if (descriptor == null) {
            throw ContractRules.invalid();
        }
        if (!declaredProviders.contains(descriptor.provider())) {
            throw new ContractEngineException(ContractEngineException.Code.UNDECLARED_PROVIDER);
        }
        ContractRegistration registration = registrations.get(descriptor.key());
        if (registration == null) {
            boolean knownContract =
                    registrations.keySet().stream().anyMatch(key -> key.startsWith(descriptor.contract() + "@"));
            throw new ContractEngineException(
                    knownContract
                            ? ContractEngineException.Code.UNSUPPORTED_VERSION
                            : ContractEngineException.Code.UNKNOWN_CONTRACT);
        }
        if (registration.descriptor().kind() != descriptor.kind()) {
            throw new ContractEngineException(ContractEngineException.Code.KIND_MISMATCH);
        }
        return registration;
    }

    public int size() {
        return registrations.size();
    }

    public Set<String> declaredProviders() {
        return declaredProviders;
    }
}
