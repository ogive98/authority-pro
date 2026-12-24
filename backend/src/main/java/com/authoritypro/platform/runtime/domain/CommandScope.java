package com.authoritypro.platform.runtime.domain;

import java.util.UUID;

public record CommandScope(UUID tenantId, UUID companyId, UUID siteId) {
    public CommandScope {
        CommandIdempotencyRules.requireUuid(tenantId);
        if (companyId != null) {
            CommandIdempotencyRules.requireUuid(companyId);
        }
        if (siteId != null) {
            if (companyId == null) {
                throw CommandIdempotencyRules.invalid();
            }
            CommandIdempotencyRules.requireUuid(siteId);
        }
    }

    public static CommandScope ofTenant(UUID tenantId) {
        return new CommandScope(tenantId, null, null);
    }
}
