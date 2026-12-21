package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.CapabilityRegistryAssembler;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.TupleFact;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRecordValidator;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import com.authoritypro.platform.runtime.application.ModuleCatalogueAssembler;
import com.authoritypro.platform.runtime.application.ModuleManifest;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.DetachedSignature;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.OwnerApproval;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.ProvenanceResult;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.ProvenanceStatement;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.TrustAnchor;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.VerificationInput;
import com.authoritypro.platform.runtime.application.TechnicalPackageValidator;
import com.authoritypro.platform.runtime.application.TechnicalPackageValidator.PackageFacts;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Drift guard for Level C P2: the public trust-anchor fixtures and the platform anchor file must
 * match the Java verifier's anchor rules, and the vocabulary of the offline anchor validator
 * {@code tools/release-trust-anchors.mjs} must stay aligned with the Java side. Everything held
 * here is public material only; the platform file carries no anchor.
 */
class ReleaseTrustAnchorsDriftGuardTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();
    private static final ProvenanceVerifier VERIFIER = new ProvenanceVerifier();
    private static final String FIXTURE_ROOT = "/authority-pro/trust-anchor-fixtures/";
    private static final String VECTOR_ROOT = "/authority-pro/release-provenance-vectors/";
    private static final String ALPHA = "authority.f01.platform.runtime.alpha";
    private static final String BETA = "authority.f01.platform.runtime.beta";

    private static final String RECORD =
            """
            {
              "catalogueVersion": "0.1.0",
              "id": "authority.f01.platform.runtime.lifecycle-read",
              "technicalName": "lifecycleRead",
              "displayName": "Lifecycle read",
              "description": "Illustrative read-only declaration of a lifecycle state query; inert example, no implementation.",
              "publisher": "AUTHORITY Architecture",
              "owner": "Runtime",
              "domain": "runtime",
              "componentType": "Capability",
              "family": "F01",
              "version": "0.1.0",
              "contractVersion": "0.1.0",
              "status": "DOCUMENTÉ",
              "lifecycleState": "Draft",
              "evidence": ["UNKNOWN — REQUIRES VERIFICATION"],
              "extensions": {}
            }
            """;

    private static final TupleFact TUPLE = new TupleFact(
            "0.1.0",
            ALPHA,
            "0.1.0",
            "1.0.0",
            "0.1.0",
            "0.1.0",
            "0.1.0",
            null,
            "compatible",
            List.of("evidence:release/2026-12-19"),
            "2026-12-19");

    private static final ModuleCatalogue MODULES = modules();
    private static final CapabilityRegistry REGISTRY = registry();

    record AnchorFile(String trustAnchorsVersion, List<Anchor> anchors) {}

    record Anchor(
            String keyId,
            String algorithm,
            String publicKey,
            String trustLevel,
            String status,
            String notBefore,
            String notAfter) {}

    record PackageFactsVector(
            String packageId,
            String moduleVersion,
            String manifestRef,
            List<String> catalogueRecordRefs,
            List<String> dependencyRefs,
            List<String> compatibilityTupleRefs,
            List<String> uiContributionRefs,
            String provenanceRef) {}

    record ApprovalVector(
            String approvalRef, String packageId, String moduleVersion, String subjectDigest, String approvedAt) {}

    record AnchorVector(
            String keyId,
            String algorithm,
            String publicKey,
            String trustLevel,
            String status,
            String notBefore,
            String notAfter) {}

    record StatementVector(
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

    record SignatureVector(String algorithm, String value) {}

    record Vector(
            String vectorVersion,
            String note,
            String trustLevel,
            PackageFactsVector packageFacts,
            ApprovalVector ownerApproval,
            String observedArtefactDigest,
            String evaluatedAt,
            AnchorVector anchor,
            StatementVector statement,
            SignatureVector signature) {}

    private static byte[] bytes(String content) {
        return content.getBytes(StandardCharsets.UTF_8);
    }

    private static ModuleManifest manifest(
            String id, List<ModuleManifest.Permission> permissions, List<ModuleManifest.UiContribution> ui) {
        return new ModuleManifest(
                "0.1.0",
                id,
                "0.1.0",
                "platform-module",
                "first-party",
                "compiled-first-party",
                List.of(),
                new ModuleManifest.Capabilities(List.of(), List.of()),
                permissions,
                new ModuleManifest.DataOwnership(List.of()),
                new ModuleManifest.Ui(ui));
    }

    private static ModuleCatalogue modules() {
        List<ModuleCatalogue.Entry> entries = new ArrayList<>();
        ModuleManifest runtime = manifest(
                "runtime",
                List.of(new ModuleManifest.Permission("platform.inventory.read", "control-plane")),
                List.of(new ModuleManifest.UiContribution(
                        "platform.inventory", "navigation", "platform.inventory", "platform.inventory.read")));
        ModuleManifest access = manifest("access", List.of(), List.of());
        for (ModuleManifest module : List.of(access, runtime)) {
            entries.add(
                    new ModuleCatalogue.Entry(module, ModuleCatalogueAssembler.digest(bytes("module:" + module.id()))));
        }
        return new ModuleCatalogue(entries, null);
    }

    private static CapabilityRegistry registry() {
        Map<String, byte[]> descriptors = new LinkedHashMap<>();
        for (String id : List.of(ALPHA, BETA)) {
            descriptors.put(id + ".json", bytes(RECORD.replace("authority.f01.platform.runtime.lifecycle-read", id)));
        }
        return new CapabilityRegistryAssembler().assemble(descriptors, MODULES, MAPPER);
    }

    private static <T> T resource(String resource, Class<T> type) {
        try (InputStream stream = ReleaseTrustAnchorsDriftGuardTest.class.getResourceAsStream(resource)) {
            assertNotNull(stream, "missing resource " + resource);
            return MAPPER.readValue(stream.readAllBytes(), type);
        } catch (IOException unreadable) {
            throw new IllegalStateException("cannot read " + resource, unreadable);
        }
    }

    private static AnchorFile fixture(String name) {
        return resource(FIXTURE_ROOT + name + ".json", AnchorFile.class);
    }

    private static Vector vector(String name) {
        return resource(VECTOR_ROOT + name + ".json", Vector.class);
    }

    private static List<TrustAnchor> anchors(AnchorFile file) {
        return file.anchors().stream()
                .map(anchor -> new TrustAnchor(
                        anchor.keyId(),
                        anchor.algorithm(),
                        anchor.publicKey(),
                        anchor.trustLevel(),
                        anchor.status(),
                        anchor.notBefore(),
                        anchor.notAfter()))
                .toList();
    }

    private static PackageFacts facts(PackageFactsVector value) {
        return new PackageFacts(
                value.packageId(),
                value.moduleVersion(),
                value.manifestRef(),
                value.catalogueRecordRefs(),
                value.dependencyRefs(),
                value.compatibilityTupleRefs(),
                value.uiContributionRefs(),
                value.provenanceRef(),
                null,
                null);
    }

    private static ProvenanceStatement statement(StatementVector value) {
        return new ProvenanceStatement(
                value.statementVersion(),
                value.statementRef(),
                value.packageId(),
                value.moduleVersion(),
                value.trustLevel(),
                value.subjectDigest(),
                value.artefactDigest(),
                value.releaseEvidenceRef(),
                value.ownerApprovalRef(),
                value.keyId(),
                value.issuedAt());
    }

    private static VerificationInput input(Vector vector, List<TrustAnchor> anchors, ProvenanceStatement statement) {
        List<OwnerApproval> approvals = vector.ownerApproval() == null
                ? List.of()
                : List.of(new OwnerApproval(
                        vector.ownerApproval().approvalRef(),
                        vector.ownerApproval().packageId(),
                        vector.ownerApproval().moduleVersion(),
                        vector.ownerApproval().subjectDigest(),
                        vector.ownerApproval().approvedAt()));
        return new VerificationInput(
                facts(vector.packageFacts()),
                REGISTRY,
                MODULES,
                List.of(TUPLE),
                statement,
                new DetachedSignature(
                        vector.signature().algorithm(), vector.signature().value()),
                anchors,
                approvals,
                vector.observedArtefactDigest(),
                Instant.parse(vector.evaluatedAt()));
    }

    @Test
    void platformAnchorFileIsEmptyVersionedAndNotPackagedAsRuntimeResource() {
        String source = read(locate("../release/trust-anchors.json", "release/trust-anchors.json"));
        AnchorFile file = MAPPER.readValue(bytes(source), AnchorFile.class);
        assertEquals("0.1.0", file.trustAnchorsVersion());
        assertNotNull(file.anchors());
        assertTrue(file.anchors().isEmpty());
        assertFalse(source.contains("PRIVATE KEY"));
        assertNull(ReleaseTrustAnchorsDriftGuardTest.class.getResource("/authority-pro/trust-anchors.json"));
        assertNull(ReleaseTrustAnchorsDriftGuardTest.class.getResource("/release/trust-anchors.json"));
    }

    @Test
    void validTwoLevelsFixtureVerifiesBothP3Vectors() {
        AnchorFile file = fixture("valid-two-levels");
        assertEquals("0.1.0", file.trustAnchorsVersion());
        assertEquals(2, file.anchors().size());
        assertEquals(
                List.of(ProvenanceVerifier.PLATFORM_FIRST_PARTY, ProvenanceVerifier.APPROVED_MODULE_PACKAGE),
                file.anchors().stream().map(Anchor::trustLevel).toList());
        assertEquals(
                List.of(ProvenanceVerifier.ACTIVE, ProvenanceVerifier.ACTIVE),
                file.anchors().stream().map(Anchor::status).toList());
        List<TrustAnchor> anchors = anchors(file);
        for (String name :
                List.of(ProvenanceVerifier.PLATFORM_FIRST_PARTY, ProvenanceVerifier.APPROVED_MODULE_PACKAGE)) {
            Vector vector = vector(name);
            assertEquals(vector.anchor().keyId(), vector.statement().keyId());
            ProvenanceResult result = VERIFIER.verify(input(vector, anchors, statement(vector.statement())));
            assertEquals("VERIFIED", result.outcome(), () -> name + " codes=" + result.codes());
            assertEquals(List.of(), result.codes());
            assertEquals(name, result.trustLevel());
            assertEquals(vector.anchor().keyId(), result.keyId());
            assertEquals(result, VERIFIER.verify(input(vector, anchors, statement(vector.statement()))));
        }
    }

    @Test
    void revokedAnchorFixtureIsRefusedWithTrustAnchorRevoked() {
        Vector vector = vector(ProvenanceVerifier.PLATFORM_FIRST_PARTY);
        ProvenanceResult result =
                VERIFIER.verify(input(vector, anchors(fixture("revoked")), statement(vector.statement())));
        assertEquals("UNTRUSTED", result.outcome());
        assertFalse(result.verified());
        assertEquals(List.of(ProvenanceVerifier.TRUST_ANCHOR_REVOKED), result.codes());
        assertNull(result.trustLevel());
        assertNull(result.keyId());
    }

    @Test
    void outOfWindowAnchorFixtureIsRefusedWithTrustAnchorOutOfWindow() {
        Vector vector = vector(ProvenanceVerifier.PLATFORM_FIRST_PARTY);
        ProvenanceResult result =
                VERIFIER.verify(input(vector, anchors(fixture("out-of-window")), statement(vector.statement())));
        assertEquals("UNTRUSTED", result.outcome());
        assertFalse(result.verified());
        assertEquals(List.of(ProvenanceVerifier.TRUST_ANCHOR_OUT_OF_WINDOW), result.codes());
        assertNull(result.trustLevel());
        assertNull(result.keyId());
    }

    @Test
    void invalidAnchorFixturesAreRefusedWithTrustAnchorInvalid() {
        Vector vector = vector(ProvenanceVerifier.PLATFORM_FIRST_PARTY);
        for (String name :
                List.of("invalid-public-key-mismatch", "invalid-algorithm", "invalid-base64", "invalid-window")) {
            ProvenanceResult result =
                    VERIFIER.verify(input(vector, anchors(fixture(name)), statement(vector.statement())));
            assertEquals("UNTRUSTED", result.outcome(), name);
            assertFalse(result.verified(), name);
            assertEquals(List.of(ProvenanceVerifier.TRUST_ANCHOR_INVALID), result.codes(), name);
            assertNull(result.trustLevel(), name);
            assertNull(result.keyId(), name);
        }
    }

    private static Path locate(String first, String second) {
        for (Path candidate : List.of(Path.of(first), Path.of(second))) {
            if (Files.isRegularFile(candidate)) return candidate;
        }
        throw new IllegalStateException("missing " + second);
    }

    private static String read(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException unreadable) {
            throw new IllegalStateException("cannot read " + path, unreadable);
        }
    }

    private static List<String> quoted(String source, String start, String end, String quote) {
        int from = source.indexOf(start);
        assertTrue(from >= 0, "missing marker " + start);
        int to = source.indexOf(end, from + start.length());
        assertTrue(to > from, "missing end marker " + end);
        String region = source.substring(from + start.length(), to);
        String token = Pattern.quote(quote);
        Matcher matcher = Pattern.compile(token + "([^" + quote + "]+)" + token).matcher(region);
        List<String> values = new ArrayList<>();
        while (matcher.find()) values.add(matcher.group(1));
        return values;
    }

    private static List<String> components(Class<?> recordType) {
        return Arrays.stream(recordType.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();
    }

    @Test
    void toolVocabularyMatchesTheJavaVerifier() {
        String tool = read(locate("../tools/release-trust-anchors.mjs", "tools/release-trust-anchors.mjs"));
        String verifier = read(locate(
                "src/main/java/com/authoritypro/platform/runtime/application/ProvenanceVerifier.java",
                "backend/src/main/java/com/authoritypro/platform/runtime/application/ProvenanceVerifier.java"));
        assertTrue(tool.contains("export const ANCHORS_VERSION = '0.1.0';"));
        assertTrue(tool.contains("export const ANCHORS_RELATIVE_PATH = 'release/trust-anchors.json';"));
        assertTrue(tool.contains("export const SIGNATURE_ALGORITHM = '"
                + ProvenanceVerifier.SignatureAlgorithm.ED25519.jcaName()
                + "';"));
        assertEquals(
                components(AnchorFile.class),
                quoted(tool, "export const ANCHORS_ROOT_FIELDS = Object.freeze([", "]);", "'"));
        assertEquals(
                components(TrustAnchor.class),
                quoted(tool, "export const ANCHOR_FIELDS = Object.freeze([", "]);", "'"));
        assertEquals(
                List.of(ProvenanceVerifier.PLATFORM_FIRST_PARTY, ProvenanceVerifier.APPROVED_MODULE_PACKAGE),
                quoted(tool, "export const TRUST_LEVELS = Object.freeze([", "]);", "'"));
        assertEquals(
                List.of(ProvenanceVerifier.ACTIVE, ProvenanceVerifier.REVOKED),
                quoted(tool, "export const ANCHOR_STATUSES = Object.freeze([", "]);", "'"));
        assertEquals(
                List.of(
                        ProvenanceVerifier.TRUST_ANCHOR_INVALID,
                        TechnicalPackageValidator.SIZE_LIMIT_EXCEEDED,
                        TechnicalPackageValidator.UNSUPPORTED_PACKAGE_CONTENT,
                        CompatibilityEvaluator.INVALID_RECORD,
                        CompatibilityTupleRecordValidator.UNKNOWN_FIELD,
                        CompatibilityTupleRecordValidator.MISSING_FIELD),
                quoted(tool, "export const SHARED_CODES = Object.freeze([", "]);", "'"));
        assertEquals(
                quoted(verifier, "PROHIBITED = List.of(", ");", "\""),
                quoted(tool, "const PROHIBITED = Object.freeze([", "]);", "'"));
        assertTrue(tool.contains("refuse('TRUST_ANCHOR_INVALID')"));
    }
}
