package com.authoritypro.controlcenter;

import tools.jackson.databind.JsonNode;

public record RefreshResult(
        boolean ok,
        String reason,
        String detail,
        Integer status,
        boolean purged,
        BootstrapVerifier.Verified verified,
        JsonNode body) {
    public static RefreshResult success(JsonNode body, BootstrapVerifier.Verified verified) {
        return new RefreshResult(true, null, "", 200, false, verified, body);
    }

    public static RefreshResult failure(String reason, String detail, Integer status, boolean purged, JsonNode body) {
        return new RefreshResult(false, reason, detail == null ? "" : detail, status, purged, null, body);
    }
}
