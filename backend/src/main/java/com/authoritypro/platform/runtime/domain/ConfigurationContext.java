package com.authoritypro.platform.runtime.domain;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Server-constructed read context; actor, membership and permissions are never accepted from a
 * request body. Deployment reads require a deployment scope with no tenant or company identifiers.
 */
public record ConfigurationContext(
        ConfigurationScope scope,
        UUID tenantId,
        UUID companyId,
        UUID actorId,
        boolean membershipVerified,
        Set<String> permissions,
        UUID requestId) {

    public ConfigurationContext {
        if (scope == null) {
            throw new ConfigurationException(ConfigurationException.Code.SCOPE_MISSING);
        }
        requireScopeFields(scope, tenantId, companyId);
        if (actorId == null) {
            throw new ConfigurationException(ConfigurationException.Code.ACTOR_MISSING);
        }
        if (!membershipVerified) {
            throw new ConfigurationException(ConfigurationException.Code.MEMBERSHIP_MISSING);
        }
        if (permissions == null) {
            throw ConfigurationRules.invalid();
        }
        Set<String> copy = new LinkedHashSet<>();
        for (String permission : permissions) {
            copy.add(ConfigurationRules.requireToken(permission));
        }
        permissions = Set.copyOf(copy);
        if (requestId == null) {
            throw new ConfigurationException(ConfigurationException.Code.REQUEST_ID_MISSING);
        }
    }

    public static ConfigurationContext deployment(UUID actorId, Set<String> permissions, UUID requestId) {
        return new ConfigurationContext(
                ConfigurationScope.DEPLOYMENT, null, null, actorId, true, permissions, requestId);
    }

    public void requirePermission(String permission) {
        String required = ConfigurationRules.requireToken(permission);
        if (!permissions.contains(required)) {
            throw new ConfigurationException(ConfigurationException.Code.PERMISSION_DENIED);
        }
    }

    private static void requireScopeFields(ConfigurationScope scope, UUID tenantId, UUID companyId) {
        boolean valid =
                switch (scope) {
                    case DEPLOYMENT -> tenantId == null && companyId == null;
                    case TENANT -> tenantId != null && companyId == null;
                    case COMPANY -> tenantId != null && companyId != null;
                };
        if (!valid) {
            throw new ConfigurationException(ConfigurationException.Code.INVALID_SCOPE);
        }
    }
}
