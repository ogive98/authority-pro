package com.authoritypro.controlcenter;

import java.time.DateTimeException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Offline evaluation of the last accepted cache; fails closed beyond every configured window. */
public final class OfflineEvaluator {
    private static final long DAY_SECONDS = 86_400L;
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final JsonNode EMPTY_OBJECT = MAPPER.readTree("{}");

    private OfflineEvaluator() {}

    public static OfflineEvaluation evaluate(CacheStore.Cache cache, ExpectedBinding expected, Instant now) {
        Objects.requireNonNull(now, "now");
        if (cache == null
                || cache.cacheVersion() != ControlCenterProtocol.CACHE_VERSION
                || cache.response() == null
                || cache.trustedKeys() == null) {
            return new OfflineEvaluation.Denied("NO_CACHE", "");
        }
        BootstrapVerifier.VerificationResult verified =
                BootstrapVerifier.verify(cache.response(), cache.trustedKeys(), expected, now, null);
        if (verified instanceof BootstrapVerifier.Rejected rejected) {
            if ("BUNDLE_STALE".equals(rejected.reason())) {
                return new OfflineEvaluation.Denied("CACHE_EXPIRED", rejected.detail());
            }
            return new OfflineEvaluation.Denied(rejected.reason(), rejected.detail());
        }
        BootstrapVerifier.Verified valid = (BootstrapVerifier.Verified) verified;
        return evaluateOfflineRights(valid.payload(), cache.response(), now);
    }

    private static OfflineEvaluation evaluateOfflineRights(JsonNode bundlePayload, JsonNode body, Instant now) {
        JsonNode licenseSection = object(body.get("license"));
        if (licenseSection == null) licenseSection = EMPTY_OBJECT;
        if (isText(licenseSection.get("state"), "REVOKED")) {
            return new OfflineEvaluation.Denied("LICENSE_REVOKED", "");
        }
        JsonNode licenseDocument = object(licenseSection.get("document"));
        JsonNode rawLicensePayload = licenseDocument == null ? null : licenseDocument.get("payload");
        if (rawLicensePayload == null || rawLicensePayload.isNull()) {
            return new OfflineEvaluation.Denied("LICENSE_REQUIRED", "");
        }
        JsonNode licensePayload = object(rawLicensePayload);
        if (licensePayload == null) {
            return new OfflineEvaluation.Denied("LICENSE_DOCUMENT_INVALID", "");
        }
        Instant expiresAt = ControlCenterCrypto.instant(text(licensePayload.get("expiresAt")));
        if (expiresAt == null) {
            return new OfflineEvaluation.Denied("LICENSE_DOCUMENT_INVALID", "");
        }
        JsonNode graceNode = licensePayload.get("graceDays");
        long graceDays =
                graceNode != null && graceNode.isIntegralNumber() && graceNode.asLong() >= 0 ? graceNode.asLong() : 0L;
        Instant graceEnd;
        try {
            graceEnd = expiresAt.plusSeconds(Math.multiplyExact(graceDays, DAY_SECONDS));
        } catch (ArithmeticException | DateTimeException invalidWindow) {
            return new OfflineEvaluation.Denied("LICENSE_DOCUMENT_INVALID", "");
        }
        String licenseState;
        if (!now.isAfter(expiresAt)) {
            licenseState = "ACTIVE";
        } else if (!now.isAfter(graceEnd)) {
            licenseState = "GRACE";
        } else {
            return new OfflineEvaluation.Denied("LICENSE_EXPIRED", "");
        }
        JsonNode entitlementSection = object(body.get("entitlement"));
        String entitlementState = entitlementSection == null ? null : text(entitlementSection.get("state"));
        JsonNode entitlementDocument = entitlementSection == null ? null : object(entitlementSection.get("document"));
        JsonNode rawEntitlementPayload = entitlementDocument == null ? null : entitlementDocument.get("payload");
        if (!"ACTIVE".equals(entitlementState) || rawEntitlementPayload == null || rawEntitlementPayload.isNull()) {
            return new OfflineEvaluation.Denied(
                    "ENTITLEMENT_INACTIVE", entitlementState == null ? "undefined" : entitlementState);
        }
        JsonNode entitlementPayload = object(rawEntitlementPayload);
        if (entitlementPayload == null) {
            return new OfflineEvaluation.Denied("ENTITLEMENT_DOCUMENT_INVALID", "");
        }
        Instant effectiveFrom = ControlCenterCrypto.instant(text(entitlementPayload.get("effectiveFrom")));
        Instant entitlementExpiresAt = ControlCenterCrypto.instant(text(entitlementPayload.get("expiresAt")));
        if (effectiveFrom == null || entitlementExpiresAt == null) {
            return new OfflineEvaluation.Denied("ENTITLEMENT_DOCUMENT_INVALID", "");
        }
        if (now.isBefore(effectiveFrom)) {
            return new OfflineEvaluation.Denied("ENTITLEMENT_NOT_EFFECTIVE", "");
        }
        if (now.isAfter(entitlementExpiresAt)) {
            return new OfflineEvaluation.Denied("ENTITLEMENT_EXPIRED", "");
        }
        List<String> modules = new ArrayList<>();
        JsonNode modulesNode = entitlementPayload.get("modules");
        if (modulesNode != null && modulesNode.isArray()) {
            for (JsonNode module : modulesNode) {
                if (module != null && module.isString()) modules.add(module.asString());
            }
        }
        JsonNode limitsNode = entitlementPayload.get("limits");
        JsonNode limits = limitsNode != null && limitsNode.isObject() ? limitsNode : EMPTY_OBJECT;
        return new OfflineEvaluation.Usable(
                licenseState,
                licensePayload,
                entitlementPayload,
                List.copyOf(modules),
                limits,
                text(bundlePayload.get("issuedAt")),
                text(bundlePayload.get("refreshAfter")),
                text(bundlePayload.get("offlineCacheUntil")));
    }

    private static JsonNode object(JsonNode value) {
        return value != null && value.isObject() ? value : null;
    }

    private static String text(JsonNode value) {
        return value != null && value.isString() ? value.asString() : null;
    }

    private static boolean isText(JsonNode value, String expected) {
        return value != null && value.isString() && expected.equals(value.asString());
    }
}
