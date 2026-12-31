package com.authoritypro.platform.runtime.domain;

import java.util.UUID;

/** Explicit control-plane or tenant scope; absent scope is rejected at construction. */
public record ContractScope(Kind kind, UUID tenantId, UUID companyId, UUID siteId) {
    public enum Kind {
        CONTROL_PLANE,
        TENANT
    }

    public ContractScope {
        if (kind == null) {
            throw ContractRules.invalid();
        }
        if (kind == Kind.CONTROL_PLANE) {
            if (tenantId != null || companyId != null || siteId != null) {
                throw ContractRules.invalid();
            }
        } else {
            if (tenantId == null || (siteId != null && companyId == null)) {
                throw ContractRules.invalid();
            }
        }
    }

    public static ContractScope controlPlane() {
        return new ContractScope(Kind.CONTROL_PLANE, null, null, null);
    }

    public static ContractScope tenant(UUID tenantId) {
        return new ContractScope(Kind.TENANT, tenantId, null, null);
    }

    public static ContractScope company(UUID tenantId, UUID companyId) {
        return new ContractScope(Kind.TENANT, tenantId, companyId, null);
    }

    public static ContractScope site(UUID tenantId, UUID companyId, UUID siteId) {
        return new ContractScope(Kind.TENANT, tenantId, companyId, siteId);
    }
}
