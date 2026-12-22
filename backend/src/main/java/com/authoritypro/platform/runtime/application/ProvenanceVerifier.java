package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.TupleFact;
import com.authoritypro.platform.runtime.application.TechnicalPackageValidator.PackageFacts;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Pure, read-only verification of the provenance of an already-assembled technical package over
 * caller-supplied facts. It re-runs package validation itself, derives the signed bytes from the
 * statement fields and checks one detached Ed25519 signature against caller-supplied trust anchors.
 * {@code VERIFIED} means that provenance was verified against the supplied anchors at the supplied
 * instant only: never safe, registered, installed, activated, authorized, entitled or executable.
 * Nothing is read from a clock, file, environment, classpath, network or storage, nothing is cached
 * and no anchor is shipped.
 */
public final class ProvenanceVerifier {
    public static final String VERIFIED = "VERIFIED";
    public static final String UNTRUSTED = "UNTRUSTED";

    public static final String PACKAGE_NOT_VALIDATED = "PACKAGE_NOT_VALIDATED";
    public static final String PROVENANCE_STATEMENT_MISSING = "PROVENANCE_STATEMENT_MISSING";
    public static final String PROVENANCE_REF_MISMATCH = "PROVENANCE_REF_MISMATCH";
    public static final String SUBJECT_DIGEST_MISMATCH = "SUBJECT_DIGEST_MISMATCH";
    public static final String ARTEFACT_DIGEST_UNOBSERVED = "ARTEFACT_DIGEST_UNOBSERVED";
    public static final String ARTEFACT_DIGEST_MISMATCH = "ARTEFACT_DIGEST_MISMATCH";
    public static final String SIGNATURE_MISSING = "SIGNATURE_MISSING";
    public static final String SIGNATURE_ALGORITHM_UNSUPPORTED = "SIGNATURE_ALGORITHM_UNSUPPORTED";
    public static final String SIGNATURE_INVALID = "SIGNATURE_INVALID";
    public static final String TRUST_ANCHOR_UNKNOWN = "TRUST_ANCHOR_UNKNOWN";
    public static final String TRUST_ANCHOR_INVALID = "TRUST_ANCHOR_INVALID";
    public static final String TRUST_ANCHOR_REVOKED = "TRUST_ANCHOR_REVOKED";
    public static final String TRUST_ANCHOR_OUT_OF_WINDOW = "TRUST_ANCHOR_OUT_OF_WINDOW";
    public static final String TRUST_LEVEL_NOT_ADMITTED = "TRUST_LEVEL_NOT_ADMITTED";
    public static final String TRUST_LEVEL_MISMATCH = "TRUST_LEVEL_MISMATCH";
    public static final String OWNER_APPROVAL_MISSING = "OWNER_APPROVAL_MISSING";
    public static final String OWNER_APPROVAL_MISMATCH = "OWNER_APPROVAL_MISMATCH";
    public static final String STATEMENT_DATE_FUTURE = "STATEMENT_DATE_FUTURE";
    /** Rollback code owned by the release gate (P6); the pure verifier itself reads no ledger. */
    public static final String PROVENANCE_ROLLBACK = "PROVENANCE_ROLLBACK";

    public static final String STATEMENT_VERSION = "0.1.0";
    public static final String STATEMENT_DOMAIN = "authority-pro/level-c/provenance-statement/0.1.0";
    public static final String SUBJECT_DOMAIN = "authority-pro/level-c/package-subject/0.1.0";
    public static final String PLATFORM_FIRST_PARTY = "platform-first-party";
    public static final String APPROVED_MODULE_PACKAGE = "approved-module-package";
    public static final String ACTIVE = "active";
    public static final String REVOKED = "revoked";

    private static final int SIGNATURE_BYTES = 64;
    private static final int MAX_TEXT = 256;
    private static final int MAX_ENCODED = 128;
    private static final int MAX_FACTS = 256;
    private static final Pattern CATALOGUE_ID = Pattern.compile(
            "^authority\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$");
    private static final Pattern VERSION = CatalogueRecordValidator.EXACT_VERSION;
    private static final Pattern REFERENCE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:/@-]*$");
    private static final Pattern LEVEL = Pattern.compile("^[a-z][a-z0-9]*(?:-[a-z0-9]+)*$");
    private static final Pattern DIGEST = Pattern.compile("^sha256:[0-9a-f]{64}$");
    private static final Pattern KEY_ID = Pattern.compile("^[0-9a-f]{64}$");
    private static final Pattern INSTANT = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z$");
    private static final Set<String> ADMITTED_LEVELS = Set.of(PLATFORM_FIRST_PARTY, APPROVED_MODULE_PACKAGE);
    private static final List<String> PROHIBITED = List.of(
            "<script",
            "javascript:",
            "data:text/html",
            "eval(",
            "new function",
            "class:",
            "jar:",
            "password=",
            "secret=",
            "token=",
            "-----begin",
            "bearer ");

    public ProvenanceResult verify(VerificationInput input) {
        if (input == null) {
            return untrusted(null, Set.of(CompatibilityEvaluator.INVALID_RECORD));
        }
        Set<String> codes = new TreeSet<>();
        PackageFacts facts = input.packageFacts();
        if (!new TechnicalPackageValidator()
                .validate(facts, input.registry(), input.modules(), input.tuples())
                .accepted()) {
            codes.add(PACKAGE_NOT_VALIDATED);
        }
        if (facts == null) {
            codes.add(CompatibilityEvaluator.INVALID_RECORD);
        }
        Instant evaluatedAt = input.evaluatedAt();
        if (evaluatedAt == null) {
            codes.add(CompatibilityEvaluator.INVALID_RECORD);
        }
        List<TrustAnchor> anchors = bounded(input.anchors(), codes);
        List<OwnerApproval> approvals = bounded(input.approvals(), codes);
        String observed = observedDigest(input.observedArtefactDigest(), codes);
        byte[] signature = signatureBytes(input.signature(), codes);
        ProvenanceStatement statement = input.statement();
        boolean signatureVerified = false;
        if (statement == null) {
            codes.add(PROVENANCE_STATEMENT_MISSING);
        } else if (validStatement(statement, codes)) {
            checkSubject(statement, facts, codes);
            if (observed != null && !observed.equals(statement.artefactDigest())) {
                codes.add(ARTEFACT_DIGEST_MISMATCH);
            }
            if (!ADMITTED_LEVELS.contains(statement.trustLevel())) {
                codes.add(TRUST_LEVEL_NOT_ADMITTED);
            }
            Instant issuedAt = instant(statement.issuedAt());
            if (evaluatedAt != null && issuedAt.isAfter(evaluatedAt)) {
                codes.add(STATEMENT_DATE_FUTURE);
            }
            PublicKey key = checkAnchor(statement, issuedAt, anchors, codes);
            if (key != null && signature != null) {
                signatureVerified = signed(key, statementPayload(statement), signature);
                if (!signatureVerified) {
                    codes.add(SIGNATURE_INVALID);
                }
            }
            if (APPROVED_MODULE_PACKAGE.equals(statement.trustLevel())) {
                checkApproval(statement, approvals, evaluatedAt, codes);
            }
        }
        String packageId = facts != null && catalogueId(facts.packageId()) ? facts.packageId() : null;
        if (!codes.isEmpty()) {
            return untrusted(packageId, codes);
        }
        if (!signatureVerified) {
            return untrusted(packageId, Set.of(SIGNATURE_INVALID));
        }
        return new ProvenanceResult(packageId, VERIFIED, statement.trustLevel(), statement.keyId(), List.of());
    }

    private static <T> List<T> bounded(List<T> supplied, Set<String> codes) {
        if (supplied == null) {
            codes.add(CompatibilityEvaluator.INVALID_RECORD);
            return List.of();
        }
        if (supplied.size() > MAX_FACTS) {
            codes.add(TechnicalPackageValidator.SIZE_LIMIT_EXCEEDED);
            return List.of();
        }
        if (supplied.contains(null)) {
            codes.add(CompatibilityEvaluator.INVALID_RECORD);
        }
        return supplied;
    }

    private static String observedDigest(String observed, Set<String> codes) {
        if (observed == null || observed.isEmpty()) {
            codes.add(ARTEFACT_DIGEST_UNOBSERVED);
            return null;
        }
        text(observed, codes);
        if (!DIGEST.matcher(observed).matches()) {
            codes.add(CompatibilityEvaluator.INVALID_RECORD);
            return null;
        }
        return observed;
    }

    private static byte[] signatureBytes(DetachedSignature signature, Set<String> codes) {
        if (signature == null || signature.value() == null || signature.value().isBlank()) {
            codes.add(SIGNATURE_MISSING);
            return null;
        }
        text(signature.algorithm(), codes);
        if (SignatureAlgorithm.of(signature.algorithm()) == null) {
            codes.add(SIGNATURE_ALGORITHM_UNSUPPORTED);
            return null;
        }
        if (signature.value().length() > MAX_ENCODED) {
            codes.add(TechnicalPackageValidator.SIZE_LIMIT_EXCEEDED);
            return null;
        }
        byte[] decoded = base64(signature.value());
        if (decoded == null || decoded.length != SIGNATURE_BYTES) {
            codes.add(SIGNATURE_INVALID);
            return null;
        }
        return decoded;
    }

    private static boolean validStatement(ProvenanceStatement statement, Set<String> codes) {
        for (String value : Arrays.asList(
                statement.statementVersion(),
                statement.statementRef(),
                statement.packageId(),
                statement.moduleVersion(),
                statement.trustLevel(),
                statement.subjectDigest(),
                statement.artefactDigest(),
                statement.releaseEvidenceRef(),
                statement.ownerApprovalRef(),
                statement.keyId(),
                statement.issuedAt())) {
            text(value, codes);
        }
        boolean valid = STATEMENT_VERSION.equals(statement.statementVersion())
                && reference(statement.statementRef())
                && catalogueId(statement.packageId())
                && matches(VERSION, statement.moduleVersion())
                && matches(LEVEL, statement.trustLevel())
                && matches(DIGEST, statement.subjectDigest())
                && matches(DIGEST, statement.artefactDigest())
                && reference(statement.releaseEvidenceRef())
                && (absent(statement.ownerApprovalRef()) || reference(statement.ownerApprovalRef()))
                && matches(KEY_ID, statement.keyId())
                && instant(statement.issuedAt()) != null;
        if (!valid) {
            codes.add(CompatibilityEvaluator.INVALID_RECORD);
        }
        return valid;
    }

    private static void checkSubject(ProvenanceStatement statement, PackageFacts facts, Set<String> codes) {
        if (facts == null) {
            codes.add(SUBJECT_DIGEST_MISMATCH);
            return;
        }
        if (!statement.statementRef().equals(facts.provenanceRef())) {
            codes.add(PROVENANCE_REF_MISMATCH);
        }
        String subject = subjectDigest(facts);
        if (!statement.packageId().equals(facts.packageId())
                || !statement.moduleVersion().equals(facts.moduleVersion())
                || !statement.subjectDigest().equals(subject)) {
            codes.add(SUBJECT_DIGEST_MISMATCH);
        }
    }

    private static PublicKey checkAnchor(
            ProvenanceStatement statement, Instant issuedAt, List<TrustAnchor> anchors, Set<String> codes) {
        Set<TrustAnchor> matching = new LinkedHashSet<>();
        for (TrustAnchor anchor : anchors) {
            if (anchor != null && statement.keyId().equals(anchor.keyId())) {
                matching.add(anchor);
            }
        }
        if (matching.isEmpty()) {
            codes.add(TRUST_ANCHOR_UNKNOWN);
            return null;
        }
        if (matching.size() > 1) {
            codes.add(TRUST_ANCHOR_INVALID);
            return null;
        }
        TrustAnchor anchor = matching.iterator().next();
        for (String value : Arrays.asList(
                anchor.algorithm(), anchor.trustLevel(), anchor.status(), anchor.notBefore(), anchor.notAfter())) {
            text(value, codes);
        }
        Instant notBefore = instant(anchor.notBefore());
        Instant notAfter = anchor.notAfter() == null ? null : instant(anchor.notAfter());
        PublicKey key = publicKey(anchor, codes);
        if (key == null
                || !ADMITTED_LEVELS.contains(anchor.trustLevel())
                || (!ACTIVE.equals(anchor.status()) && !REVOKED.equals(anchor.status()))
                || notBefore == null
                || (anchor.notAfter() != null && (notAfter == null || notAfter.isBefore(notBefore)))) {
            codes.add(TRUST_ANCHOR_INVALID);
            return null;
        }
        if (REVOKED.equals(anchor.status())) {
            codes.add(TRUST_ANCHOR_REVOKED);
        }
        if (!anchor.trustLevel().equals(statement.trustLevel())) {
            codes.add(TRUST_LEVEL_MISMATCH);
        }
        if (issuedAt.isBefore(notBefore) || (notAfter != null && issuedAt.isAfter(notAfter))) {
            codes.add(TRUST_ANCHOR_OUT_OF_WINDOW);
        }
        return key;
    }

    private static PublicKey publicKey(TrustAnchor anchor, Set<String> codes) {
        if (SignatureAlgorithm.of(anchor.algorithm()) == null || anchor.publicKey() == null) {
            return null;
        }
        if (anchor.publicKey().length() > MAX_ENCODED) {
            codes.add(TechnicalPackageValidator.SIZE_LIMIT_EXCEEDED);
            return null;
        }
        byte[] encoded = base64(anchor.publicKey());
        if (encoded == null || !anchor.keyId().equals(HexFormat.of().formatHex(sha256(encoded)))) {
            return null;
        }
        try {
            return KeyFactory.getInstance(SignatureAlgorithm.ED25519.jcaName())
                    .generatePublic(new X509EncodedKeySpec(encoded));
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            return null;
        }
    }

    private static void checkApproval(
            ProvenanceStatement statement, List<OwnerApproval> approvals, Instant evaluatedAt, Set<String> codes) {
        Set<OwnerApproval> matching = new LinkedHashSet<>();
        if (!absent(statement.ownerApprovalRef())) {
            for (OwnerApproval approval : approvals) {
                if (approval != null && statement.ownerApprovalRef().equals(approval.approvalRef())) {
                    matching.add(approval);
                }
            }
        }
        if (matching.isEmpty()) {
            codes.add(OWNER_APPROVAL_MISSING);
            return;
        }
        if (matching.size() > 1) {
            codes.add(OWNER_APPROVAL_MISMATCH);
            return;
        }
        OwnerApproval approval = matching.iterator().next();
        for (String value : Arrays.asList(
                approval.packageId(), approval.moduleVersion(), approval.subjectDigest(), approval.approvedAt())) {
            text(value, codes);
        }
        Instant approvedAt = instant(approval.approvedAt());
        if (!statement.packageId().equals(approval.packageId())
                || !statement.moduleVersion().equals(approval.moduleVersion())
                || !statement.subjectDigest().equals(approval.subjectDigest())
                || approvedAt == null
                || evaluatedAt == null
                || approvedAt.isAfter(evaluatedAt)) {
            codes.add(OWNER_APPROVAL_MISMATCH);
        }
    }

    private static boolean signed(PublicKey key, byte[] payload, byte[] signature) {
        try {
            Signature verifier = Signature.getInstance(SignatureAlgorithm.ED25519.jcaName());
            verifier.initVerify(key);
            verifier.update(payload);
            return verifier.verify(signature);
        } catch (GeneralSecurityException invalid) {
            return false;
        }
    }

    private static byte[] statementPayload(ProvenanceStatement statement) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        field(out, STATEMENT_DOMAIN);
        field(out, statement.statementVersion());
        field(out, statement.statementRef());
        field(out, statement.packageId());
        field(out, statement.moduleVersion());
        field(out, statement.trustLevel());
        field(out, statement.subjectDigest());
        field(out, statement.artefactDigest());
        field(out, statement.releaseEvidenceRef());
        field(out, statement.ownerApprovalRef());
        field(out, statement.keyId());
        field(out, statement.issuedAt());
        return out.toByteArray();
    }

    private static String subjectDigest(PackageFacts facts) {
        List<List<String>> lists = Arrays.asList(
                facts.catalogueRecordRefs(),
                facts.dependencyRefs(),
                facts.compatibilityTupleRefs(),
                facts.uiContributionRefs());
        if (lists.contains(null)) {
            return null;
        }
        for (List<String> refs : lists) {
            if (refs.contains(null)) {
                return null;
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        field(out, SUBJECT_DOMAIN);
        field(out, facts.packageId());
        field(out, facts.moduleVersion());
        field(out, facts.manifestRef());
        for (List<String> refs : lists) {
            List<String> ordered = new ArrayList<>(refs);
            Collections.sort(ordered);
            count(out, ordered.size());
            for (String ref : ordered) {
                field(out, ref);
            }
        }
        return "sha256:" + HexFormat.of().formatHex(sha256(out.toByteArray()));
    }

    private static void field(ByteArrayOutputStream out, String value) {
        byte[] bytes = value == null ? new byte[0] : value.getBytes(StandardCharsets.UTF_8);
        count(out, bytes.length);
        out.writeBytes(bytes);
    }

    private static void count(ByteArrayOutputStream out, int value) {
        out.writeBytes(ByteBuffer.allocate(Integer.BYTES).putInt(value).array());
    }

    private static byte[] sha256(byte[] content) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(content);
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", unavailable);
        }
    }

    private static byte[] base64(String value) {
        try {
            byte[] decoded = Base64.getDecoder().decode(value);
            return Base64.getEncoder().encodeToString(decoded).equals(value) ? decoded : null;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private static Instant instant(String value) {
        if (value == null || !INSTANT.matcher(value).matches()) return null;
        try {
            // Instant.parse accepts 24:00:00 and a leap second; only the canonical spelling is admitted.
            Instant parsed = Instant.parse(value);
            return parsed.toString().equals(value) ? parsed : null;
        } catch (DateTimeParseException invalid) {
            return null;
        }
    }

    private static void text(String value, Set<String> codes) {
        if (value == null) return;
        if (value.length() > MAX_TEXT) {
            codes.add(TechnicalPackageValidator.SIZE_LIMIT_EXCEEDED);
        }
        String lower = value.toLowerCase(Locale.ROOT);
        for (String marker : PROHIBITED) {
            if (lower.contains(marker)) {
                codes.add(TechnicalPackageValidator.UNSUPPORTED_PACKAGE_CONTENT);
                return;
            }
        }
    }

    private static boolean absent(String value) {
        return value == null || value.isEmpty();
    }

    private static boolean matches(Pattern pattern, String value) {
        return value != null
                && value.length() <= MAX_TEXT
                && pattern.matcher(value).matches();
    }

    private static boolean reference(String value) {
        return matches(REFERENCE, value);
    }

    private static boolean catalogueId(String value) {
        if (!matches(CATALOGUE_ID, value) || value.length() > CatalogueRecordValidator.MAX_CATALOGUE_ID_LENGTH)
            return false;
        String[] segments = value.split("\\.");
        int sum = 0;
        for (int index = 1; index < segments.length; index++) sum += segments[index].length();
        return sum <= CatalogueRecordValidator.SEGMENT_BUDGET;
    }

    private static ProvenanceResult untrusted(String packageId, Set<String> codes) {
        return new ProvenanceResult(packageId, UNTRUSTED, null, null, List.copyOf(new TreeSet<>(codes)));
    }

    private static <T> List<T> copy(List<T> supplied) {
        return supplied == null ? null : Collections.unmodifiableList(new ArrayList<>(supplied));
    }

    /** Closed set of admitted signature algorithms; exactly one value. */
    public enum SignatureAlgorithm {
        ED25519("Ed25519");

        private final String jcaName;

        SignatureAlgorithm(String jcaName) {
            this.jcaName = jcaName;
        }

        public String jcaName() {
            return jcaName;
        }

        static SignatureAlgorithm of(String name) {
            return ED25519.jcaName.equals(name) ? ED25519 : null;
        }
    }

    /**
     * Caller-supplied verification facts. The verifier re-runs package validation on the package
     * facts and never accepts a claimed outcome; lists are immutable copies.
     */
    public record VerificationInput(
            PackageFacts packageFacts,
            CapabilityRegistry registry,
            ModuleCatalogue modules,
            List<TupleFact> tuples,
            ProvenanceStatement statement,
            DetachedSignature signature,
            List<TrustAnchor> anchors,
            List<OwnerApproval> approvals,
            String observedArtefactDigest,
            Instant evaluatedAt) {

        public VerificationInput {
            tuples = copy(tuples);
            anchors = copy(anchors);
            approvals = copy(approvals);
        }
    }

    /**
     * Provenance statement produced by the platform release process, outside the package and its
     * descriptors. {@code ownerApprovalRef} is the only optional field.
     */
    public record ProvenanceStatement(
            String statementVersion,
            String statementRef,
            String packageId,
            String moduleVersion,
            String trustLevel,
            String subjectDigest,
            String artefactDigest,
            String releaseEvidenceRef,
            String ownerApprovalRef,
            String keyId,
            String issuedAt) {}

    /** Detached base64 signature over the derived statement payload. */
    public record DetachedSignature(String algorithm, String value) {}

    /** Public trust anchor fact vouching for exactly one trust level; never carries private material. */
    public record TrustAnchor(
            String keyId,
            String algorithm,
            String publicKey,
            String trustLevel,
            String status,
            String notBefore,
            String notAfter) {}

    /** Recorded owner approval fact for one package version and subject digest. */
    public record OwnerApproval(
            String approvalRef, String packageId, String moduleVersion, String subjectDigest, String approvedAt) {}

    /**
     * Verification result with bounded, sorted codes. {@code VERIFIED} always has an empty code list;
     * {@code UNTRUSTED} never carries a trust level or key id.
     */
    public record ProvenanceResult(
            String packageId, String outcome, String trustLevel, String keyId, List<String> codes) {
        public ProvenanceResult {
            codes = List.copyOf(codes);
        }

        public boolean verified() {
            return VERIFIED.equals(outcome);
        }
    }
}
