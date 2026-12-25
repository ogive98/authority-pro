package com.authoritypro.controlcenter;

import java.util.List;
import tools.jackson.databind.JsonNode;

public sealed interface OfflineEvaluation permits OfflineEvaluation.Usable, OfflineEvaluation.Denied {
    record Usable(
            String licenseState,
            JsonNode license,
            JsonNode entitlement,
            List<String> modules,
            JsonNode limits,
            String issuedAt,
            String refreshAfter,
            String offlineCacheUntil)
            implements OfflineEvaluation {}

    record Denied(String reason, String detail) implements OfflineEvaluation {}
}
