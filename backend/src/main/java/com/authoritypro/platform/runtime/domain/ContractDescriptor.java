package com.authoritypro.platform.runtime.domain;

/**
 * Stable provider-owned contract declaration. The provider keeps semantics, DTOs and version
 * compatibility; the runtime catalogue stores this metadata only.
 */
public record ContractDescriptor(ContractKind kind, String contract, int version, String provider) {
    public ContractDescriptor {
        if (kind == null) {
            throw ContractRules.invalid();
        }
        contract = ContractRules.requireToken(contract);
        version = ContractRules.requireVersion(version);
        provider = ContractRules.requireToken(provider);
    }

    public String key() {
        return contract + "@" + version;
    }
}
