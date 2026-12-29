package com.authoritypro.controlcenter;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * Pure verification of a Control Center bootstrap response (L17 / CC-ADR-027): trusted signing
 * keys, Ed25519 bundle, canonical document hashes, installation binding, freshness and anti-replay.
 * It never reads the environment, a clock, storage or the network and never grants a permission.
 */
public final class BootstrapVerifier {
    private static final Set<String> DOCUMENT_LICENSE_STATES = Set.of("ACTIVE", "GRACE", "EXPIRED");
    private static final Set<String> DOCUMENT_ENTITLEMENT_STATES = Set.of("ACTIVE");

    private BootstrapVerifier() {}

    public sealed interface VerificationResult permits Verified, Rejected {}

    public record Verified(
            JsonNode bundle,
            JsonNode payload,
            String licenseState,
            JsonNode licensePayload,
            String entitlementState,
            String assignmentId,
            JsonNode entitlementPayload)
            implements VerificationResult {}

    public record Rejected(String reason, String detail) implements VerificationResult {}

    public static Rejected rejected(String reason, String detail) {
        return new Rejected(reason, detail == null ? "" : detail);
    }

    public static VerificationResult verify(
            JsonNode input, List<TrustedKey> trustedKeys, ExpectedBinding expected, Instant now, Instant lastIssuedAt) {
        Map<String, TrustedKey> anchors = new LinkedHashMap<>();
        if (trustedKeys != null) {
            for (TrustedKey key : trustedKeys) {
                if (key != null && key.trustAnchor()) anchors.put(key.keyId(), key);
            }
        }
        JsonNode body = object(input);
        if (body == null) return rejected("BUNDLE_MISSING", "");
        JsonNode bundle = object(body.get("bundle"));
        if (bundle == null) return rejected("BUNDLE_MISSING", "");
        if (!isIntegralOne(bundle.get("v"))
                || !isText(bundle.get("alg"), "ed25519")
                || text(bundle.get("signature")) == null) {
            return rejected("BUNDLE_FORMAT_INVALID", "");
        }
        JsonNode payload = object(bundle.get("payload"));
        if (payload == null) return rejected("BUNDLE_FORMAT_INVALID", "payload missing");
        String bundleKeyId = text(bundle.get("keyId"));
        TrustedKey anchor = bundleKeyId == null ? null : anchors.get(bundleKeyId);
        if (anchor == null) {
            return rejected("BUNDLE_KEY_UNKNOWN", detailText(bundle.get("keyId")));
        }
        JsonNode signing = object(body.get("signing"));
        if (signing == null
                || !isText(signing.get("algorithm"), "ed25519")
                || !isText(signing.get("keyId"), bundleKeyId)
                || !isText(signing.get("publicKey"), anchor.publicKey())) {
            return rejected(
                    "BUNDLE_SIGNING_KEY_MISMATCH",
                    detailText(signing == null ? null : signing.get("keyId")) + "/" + detailText(bundle.get("keyId")));
        }
        if (!ControlCenterCrypto.verifyEnvelope(bundle, anchor.publicKey())) {
            return rejected("BUNDLE_SIGNATURE_INVALID", "");
        }
        if (!isIntegralOne(payload.get("bundleVersion"))
                || !isText(payload.get("issuer"), ControlCenterProtocol.ISSUER)) {
            return rejected(
                    "BUNDLE_FORMAT_INVALID",
                    detailText(payload.get("bundleVersion")) + "/" + detailText(payload.get("issuer")));
        }
        String bindingError = checkBinding(payload, expected);
        if (bindingError == null) bindingError = checkResponseConsistency(body, payload);
        if (bindingError != null) {
            return rejected("BUNDLE_BINDING_MISMATCH", bindingError);
        }
        Instant issuedAt = ControlCenterCrypto.instant(text(payload.get("issuedAt")));
        Instant offlineCacheUntil = ControlCenterCrypto.instant(text(payload.get("offlineCacheUntil")));
        Instant refreshAfter = ControlCenterCrypto.instant(text(payload.get("refreshAfter")));
        if (issuedAt == null || offlineCacheUntil == null || refreshAfter == null) {
            return rejected("BUNDLE_TIMESTAMP_INVALID", "");
        }
        if (now != null && now.isAfter(offlineCacheUntil)) {
            return rejected("BUNDLE_STALE", "now=" + now + " offlineCacheUntil=" + offlineCacheUntil);
        }
        if (lastIssuedAt != null && !issuedAt.isAfter(lastIssuedAt)) {
            return rejected("BUNDLE_REPLAYED", "issuedAt=" + detailText(payload.get("issuedAt")));
        }
        DocumentCheck license = checkDocument(
                body.get("license"),
                "licenseDocumentHash",
                payload,
                anchors,
                "LICENSE",
                new DocumentPolicy(
                        ControlCenterProtocol.LICENSE_STATES,
                        DOCUMENT_LICENSE_STATES,
                        "licenseState",
                        (documentPayload, bundlePayload, section) -> {
                            if (!Objects.equals(documentPayload.get("customerId"), bundlePayload.get("customerId"))) {
                                return "license customerId";
                            }
                            if (!Objects.equals(documentPayload.get("edition"), bundlePayload.get("edition"))) {
                                return "license edition";
                            }
                            return null;
                        }));
        if (license instanceof DocumentRejected rejected) return rejected.rejection();
        JsonNode licensePayload = ((DocumentPresent) license).payload();
        DocumentCheck entitlement = checkDocument(
                body.get("entitlement"),
                "entitlementDocumentHash",
                payload,
                anchors,
                "ENTITLEMENT",
                new DocumentPolicy(
                        ControlCenterProtocol.ENTITLEMENT_STATES,
                        DOCUMENT_ENTITLEMENT_STATES,
                        "entitlementState",
                        (documentPayload, bundlePayload, section) -> {
                            if (!Objects.equals(documentPayload.get("assignmentId"), section.get("assignmentId"))) {
                                return "entitlement assignmentId";
                            }
                            if (!Objects.equals(documentPayload.get("customerId"), bundlePayload.get("customerId"))) {
                                return "entitlement customerId";
                            }
                            if (!Objects.equals(documentPayload.get("instanceId"), bundlePayload.get("instanceId"))) {
                                return "entitlement instanceId";
                            }
                            return null;
                        }));
        if (entitlement instanceof DocumentRejected rejected) return rejected.rejection();
        JsonNode entitlementPayload = ((DocumentPresent) entitlement).payload();
        JsonNode licenseSection = object(body.get("license"));
        JsonNode entitlementSection = object(body.get("entitlement"));
        return new Verified(
                bundle,
                payload,
                text(licenseSection == null ? null : licenseSection.get("state")),
                licensePayload,
                text(entitlementSection == null ? null : entitlementSection.get("state")),
                text(entitlementSection == null ? null : entitlementSection.get("assignmentId")),
                entitlementPayload);
    }

    private static String checkBinding(JsonNode payload, ExpectedBinding expected) {
        if (expected == null) return "expected binding missing";
        if (!isText(payload.get("installationId"), expected.installationId())) return "installationId";
        if (!isText(payload.get("instanceId"), expected.instanceId())) return "instanceId";
        if (!isText(payload.get("customerId"), expected.customerId())) return "customerId";
        if (!isText(payload.get("edition"), expected.edition())) return "edition";
        if (!isText(payload.get("environment"), expected.environment())) return "environment";
        return null;
    }

    private static String checkResponseConsistency(JsonNode body, JsonNode payload) {
        JsonNode installation = object(body.get("installation"));
        if (!Objects.equals(installation == null ? null : installation.get("id"), payload.get("installationId"))) {
            return "response installation.id";
        }
        JsonNode instance = object(body.get("instance"));
        if (instance == null) return "response instance.id";
        if (!Objects.equals(instance.get("id"), payload.get("instanceId"))) return "response instance.id";
        if (!Objects.equals(instance.get("customerId"), payload.get("customerId"))) {
            return "response instance.customerId";
        }
        if (!Objects.equals(instance.get("edition"), payload.get("edition"))) {
            return "response instance.edition";
        }
        if (!Objects.equals(instance.get("environment"), payload.get("environment"))) {
            return "response instance.environment";
        }
        JsonNode customer = object(body.get("customer"));
        if (!Objects.equals(customer == null ? null : customer.get("id"), payload.get("customerId"))) {
            return "response customer.id";
        }
        return null;
    }

    private sealed interface DocumentCheck permits DocumentPresent, DocumentRejected {}

    private record DocumentPresent(JsonNode payload) implements DocumentCheck {}

    private record DocumentRejected(Rejected rejection) implements DocumentCheck {}

    private record DocumentPolicy(
            Set<String> states, Set<String> documentStates, String stateField, PayloadCheck checkPayload) {}

    @FunctionalInterface
    private interface PayloadCheck {
        String check(JsonNode documentPayload, JsonNode bundlePayload, JsonNode section);
    }

    private static DocumentCheck checkDocument(
            JsonNode rawSection,
            String hashKey,
            JsonNode bundlePayload,
            Map<String, TrustedKey> anchors,
            String label,
            DocumentPolicy policy) {
        JsonNode section = object(rawSection);
        String state = text(section == null ? null : section.get("state"));
        if (section == null
                || state == null
                || !policy.states().contains(state)
                || !isText(bundlePayload.get(policy.stateField()), state)) {
            return new DocumentRejected(rejected(
                    "BUNDLE_DOCUMENT_INCONSISTENT",
                    label + " state " + state + "/" + detailText(bundlePayload.get(policy.stateField()))));
        }
        JsonNode rawDocument = section.get("document");
        boolean documentPresent = rawDocument != null && !rawDocument.isNull();
        JsonNode document = object(rawDocument);
        boolean hasHash = bundlePayload.has(hashKey);
        boolean expectsDocument = policy.documentStates().contains(state);
        if (expectsDocument && (!documentPresent || !hasHash)) {
            return new DocumentRejected(
                    rejected("BUNDLE_DOCUMENT_INCONSISTENT", label + " document missing for " + state));
        }
        if (!expectsDocument && (documentPresent || hasHash)) {
            return new DocumentRejected(
                    rejected("BUNDLE_DOCUMENT_INCONSISTENT", label + " document present for " + state));
        }
        if (!documentPresent) {
            return new DocumentPresent(null);
        }
        if (document == null
                || !isIntegralOne(document.get("v"))
                || !isText(document.get("alg"), "ed25519")
                || text(document.get("signature")) == null
                || object(document.get("payload")) == null) {
            return new DocumentRejected(rejected(label + "_FORMAT_INVALID", ""));
        }
        String keyId = text(document.get("keyId"));
        TrustedKey anchor = keyId == null ? null : anchors.get(keyId);
        if (anchor == null) {
            return new DocumentRejected(rejected(label + "_KEY_UNKNOWN", detailText(document.get("keyId"))));
        }
        if (!ControlCenterCrypto.verifyEnvelope(document, anchor.publicKey())) {
            return new DocumentRejected(rejected(label + "_SIGNATURE_INVALID", ""));
        }
        if (!Objects.equals(ControlCenterCrypto.payloadHash(document), text(bundlePayload.get(hashKey)))) {
            return new DocumentRejected(rejected(label + "_HASH_MISMATCH", ""));
        }
        JsonNode documentPayload = document.get("payload");
        String bindingError = policy.checkPayload().check(documentPayload, bundlePayload, section);
        if (bindingError != null) {
            return new DocumentRejected(rejected(label + "_BINDING_MISMATCH", bindingError));
        }
        return new DocumentPresent(documentPayload);
    }

    private static JsonNode object(JsonNode value) {
        return value != null && value.isObject() ? value : null;
    }

    private static String text(JsonNode value) {
        return value != null && value.isString() ? value.asString() : null;
    }

    private static boolean isText(JsonNode value, String expected) {
        return value != null && value.isString() && expected != null && expected.equals(value.asString());
    }

    private static boolean isIntegralOne(JsonNode value) {
        return value != null && value.isIntegralNumber() && value.asInt() == 1;
    }

    private static String detailText(JsonNode value) {
        if (value == null) return "null";
        return value.isString() ? value.asString() : value.toString();
    }
}
