package com.authoritypro.platform.runtime.infrastructure.http;

import java.net.URI;
import java.util.Objects;
import java.util.Set;

/**
 * Fail-closed settings of the production HTTP profile (ADR-0013). Nothing here is
 * inferred: a missing HTTPS public URL or an unusable proxy allow-list refuses startup.
 */
public record ProductionHttpProfile(String publicUrl, String trustedProxies) {
    private static final Set<String> MATCH_EVERYTHING = Set.of(".*", ".+", "^.*", ".*$", "^.*$", "^$", "^.*?$");

    public ProductionHttpProfile {
        Objects.requireNonNull(publicUrl);
        Objects.requireNonNull(trustedProxies);
    }

    public static ProductionHttpProfile validate(String publicUrl, String trustedProxies) {
        String url = publicUrl == null ? "" : publicUrl.trim();
        URI parsed;
        try {
            parsed = URI.create(url);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException("PRODUCTION_HTTPS_URL_REQUIRED");
        }
        if (!"https".equalsIgnoreCase(parsed.getScheme())
                || parsed.getHost() == null
                || parsed.getHost().isBlank()) {
            throw new IllegalStateException("PRODUCTION_HTTPS_URL_REQUIRED");
        }
        String proxies = trustedProxies == null ? "" : trustedProxies.trim();
        if (proxies.isEmpty()) {
            throw new IllegalStateException("PRODUCTION_PROXY_TRUST_REQUIRED");
        }
        for (String token : proxies.split(",")) {
            String entry = token.trim();
            if (entry.isEmpty() || MATCH_EVERYTHING.contains(entry)) {
                throw new IllegalStateException("PRODUCTION_PROXY_TRUST_TOO_BROAD");
            }
        }
        return new ProductionHttpProfile(parsed.toString(), proxies);
    }
}
