package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.CapabilityRegistryAssembler;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.TupleFact;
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
 * Drift guard for Level C P3: the public verification vectors produced by the offline signing
 * tool {@code tools/release-provenance-sign.mjs} with discarded ephemeral keys must verify under
 * the Java verifier, and the tool vocabulary must stay aligned with the Java side. Vectors hold
 * public material and signatures only.
 */
class ReleaseProvenanceSigningDriftGuardTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();
    private static final ProvenanceVerifier VERIFIER = new ProvenanceVerifier();
    private static final String VECTOR_ROOT = "/authority-pro/release-provenance-vectors/";
    private static final String ALPHA = "authority.f01.platform.runtime.alpha";
    private static final String BETA = "authority.f01.platform.runtime.beta";
    private static final String PACKAGE = "authority.f01.platform.runtime.package";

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

    private static Vector vector(String name) {
        String resource = VECTOR_ROOT + name + ".json";
        try (InputStream stream = ReleaseProvenanceSigningDriftGuardTest.class.getResourceAsStream(resource)) {
            assertNotNull(stream, "missing vector resource " + resource);
            return MAPPER.readValue(stream.readAllBytes(), Vector.class);
        } catch (IOException unreadable) {
            throw new IllegalStateException("cannot read " + resource, unreadable);
        }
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

    private static VerificationInput input(Vector vector, ProvenanceStatement statement) {
        AnchorVector anchor = vector.anchor();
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
                List.of(new TrustAnchor(
                        anchor.keyId(),
                        anchor.algorithm(),
                        anchor.publicKey(),
                        anchor.trustLevel(),
                        anchor.status(),
                        anchor.notBefore(),
                        anchor.notAfter())),
                approvals,
                vector.observedArtefactDigest(),
                Instant.parse(vector.evaluatedAt()));
    }

    private static void assertVectorVerified(String name, boolean approved) {
        Vector vector = vector(name);
        assertEquals("0.1.0", vector.vectorVersion());
        assertEquals(name, vector.trustLevel());
        assertEquals(name, vector.statement().trustLevel());
        assertEquals(name, vector.anchor().trustLevel());
        assertEquals(vector.anchor().keyId(), vector.statement().keyId());
        if (approved) {
            assertNotNull(vector.ownerApproval());
            assertEquals(
                    vector.ownerApproval().approvalRef(), vector.statement().ownerApprovalRef());
            assertEquals(
                    vector.statement().subjectDigest(), vector.ownerApproval().subjectDigest());
        } else {
            assertNull(vector.ownerApproval());
            assertNull(vector.statement().ownerApprovalRef());
        }
        ProvenanceResult result = VERIFIER.verify(input(vector, statement(vector.statement())));
        assertEquals("VERIFIED", result.outcome(), () -> "codes=" + result.codes());
        assertTrue(result.verified());
        assertEquals(List.of(), result.codes());
        assertEquals(PACKAGE, result.packageId());
        assertEquals(name, result.trustLevel());
        assertEquals(vector.anchor().keyId(), result.keyId());
        assertEquals(result, VERIFIER.verify(input(vector, statement(vector.statement()))));
    }

    @Test
    void platformFirstPartyVectorVerifiesUnderJavaVerifier() {
        assertVectorVerified("platform-first-party", false);
    }

    @Test
    void approvedModulePackageVectorVerifiesUnderJavaVerifier() {
        assertVectorVerified("approved-module-package", true);
    }

    @Test
    void tamperedVectorStatementsAreUntrustedWithInvalidSignature() {
        for (String name : List.of("platform-first-party", "approved-module-package")) {
            Vector vector = vector(name);
            StatementVector original = vector.statement();
            StatementVector tampered = new StatementVector(
                    original.statementVersion(),
                    original.statementRef(),
                    original.packageId(),
                    original.moduleVersion(),
                    original.trustLevel(),
                    original.subjectDigest(),
                    original.artefactDigest(),
                    "evidence:release/2026-12-22",
                    original.ownerApprovalRef(),
                    original.keyId(),
                    original.issuedAt());
            ProvenanceResult result = VERIFIER.verify(input(vector, statement(tampered)));
            assertEquals("UNTRUSTED", result.outcome());
            assertFalse(result.verified());
            assertTrue(
                    result.codes().contains(ProvenanceVerifier.SIGNATURE_INVALID),
                    () -> name + " codes=" + result.codes());
            assertNull(result.trustLevel());
            assertNull(result.keyId());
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
        String tool = read(locate("../tools/release-provenance-sign.mjs", "tools/release-provenance-sign.mjs"));
        String verifier = read(locate(
                "src/main/java/com/authoritypro/platform/runtime/application/ProvenanceVerifier.java",
                "backend/src/main/java/com/authoritypro/platform/runtime/application/ProvenanceVerifier.java"));
        assertTrue(tool.contains("export const STATEMENT_VERSION = '" + ProvenanceVerifier.STATEMENT_VERSION + "';"));
        assertTrue(tool.contains("export const STATEMENT_DOMAIN = '" + ProvenanceVerifier.STATEMENT_DOMAIN + "';"));
        assertTrue(tool.contains("export const SUBJECT_DOMAIN = '" + ProvenanceVerifier.SUBJECT_DOMAIN + "';"));
        assertTrue(tool.contains("export const SIGNATURE_ALGORITHM = 'Ed25519';"));
        assertEquals(
                List.of(ProvenanceVerifier.PLATFORM_FIRST_PARTY, ProvenanceVerifier.APPROVED_MODULE_PACKAGE),
                quoted(tool, "export const TRUST_LEVELS = Object.freeze([", "]);", "'"));
        List<String> statementFields = quoted(tool, "export const STATEMENT_FIELDS = Object.freeze([", "]);", "'");
        assertEquals(components(ProvenanceStatement.class), statementFields);
        assertEquals(
                components(PackageFacts.class).subList(0, 8),
                quoted(tool, "export const FACT_FIELDS = Object.freeze([", "]);", "'"));
        assertEquals(
                components(PackageFacts.class).subList(3, 7),
                quoted(tool, "export const REFERENCE_LIST_FIELDS = Object.freeze([", "]);", "'"));
        assertEquals(
                quoted(verifier, "PROHIBITED = List.of(", ");", "\""),
                quoted(tool, "const PROHIBITED = Object.freeze([", "]);", "'"));
    }
}
