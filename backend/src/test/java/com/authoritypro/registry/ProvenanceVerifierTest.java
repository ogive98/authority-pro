package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Key material in this test is ephemeral: every pair is generated in JVM memory, per test, and is
 * never written to disk, to a resource or to any output.
 */
class ProvenanceVerifierTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();
    private static final ProvenanceVerifier VERIFIER = new ProvenanceVerifier();
    private static final String ALPHA = "authority.f01.platform.runtime.alpha";
    private static final String BETA = "authority.f01.platform.runtime.beta";
    private static final String PACKAGE = "authority.f01.platform.runtime.package";
    private static final String PROVENANCE = "release:2026-12-19";
    private static final String EVIDENCE = "evidence:release/2026-12-19";
    private static final String APPROVAL = "approval:2026-12-19/001";
    private static final String FIRST_PARTY = "platform-first-party";
    private static final String APPROVED = "approved-module-package";
    private static final String STATEMENT_TAG = "authority-pro/level-c/provenance-statement/0.1.0";
    private static final String SUBJECT_TAG = "authority-pro/level-c/package-subject/0.1.0";
    private static final String ARTEFACT = "sha256:" + "ab".repeat(32);
    private static final String NOT_BEFORE = "2026-01-01T00:00:00Z";
    private static final String ISSUED_AT = "2026-12-19T08:00:00Z";
    private static final String APPROVED_AT = "2026-12-19T09:00:00Z";
    private static final Instant EVALUATED_AT = Instant.parse("2026-12-19T12:00:00Z");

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
            List.of(EVIDENCE),
            "2026-12-19");

    private static final ModuleCatalogue MODULES = modules();
    private static final CapabilityRegistry REGISTRY = registry();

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

    private static PackageFacts facts(List<String> catalogueRefs, String provenanceRef) {
        return new PackageFacts(
                PACKAGE,
                "0.1.0",
                "runtime",
                catalogueRefs,
                List.of(ALPHA + "@0.1.0"),
                List.of(TUPLE.ref()),
                List.of("platform.inventory"),
                provenanceRef,
                null,
                null);
    }

    private static PackageFacts validFacts() {
        return facts(List.of(ALPHA, BETA), PROVENANCE);
    }

    private static KeyPair keyPair() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    private static String sha256Hex(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    private static String keyId(KeyPair pair) {
        return sha256Hex(pair.getPublic().getEncoded());
    }

    private static String publicKey(KeyPair pair) {
        return Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());
    }

    private static void field(DataOutputStream out, String value) throws IOException {
        byte[] content = value == null ? new byte[0] : bytes(value);
        out.writeInt(content.length);
        out.write(content);
    }

    /** Independent re-implementation of the §12 subject encoding, used as the test oracle. */
    private static String subjectDigest(PackageFacts facts) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            field(out, SUBJECT_TAG);
            field(out, facts.packageId());
            field(out, facts.moduleVersion());
            field(out, facts.manifestRef());
            for (List<String> refs : List.of(
                    facts.catalogueRecordRefs(),
                    facts.dependencyRefs(),
                    facts.compatibilityTupleRefs(),
                    facts.uiContributionRefs())) {
                List<String> ordered = new ArrayList<>(refs);
                Collections.sort(ordered);
                out.writeInt(ordered.size());
                for (String ref : ordered) {
                    field(out, ref);
                }
            }
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
        return "sha256:" + sha256Hex(buffer.toByteArray());
    }

    /** Independent re-implementation of the §12 statement payload, used as the test oracle. */
    private static byte[] payload(String tag, ProvenanceStatement statement) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            field(out, tag);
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
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
        return buffer.toByteArray();
    }

    private static DetachedSignature sign(KeyPair pair, String tag, ProvenanceStatement statement) {
        try {
            Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(pair.getPrivate());
            signer.update(payload(tag, statement));
            return new DetachedSignature("Ed25519", Base64.getEncoder().encodeToString(signer.sign()));
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    private static DetachedSignature sign(KeyPair pair, ProvenanceStatement statement) {
        return sign(pair, STATEMENT_TAG, statement);
    }

    private static ProvenanceStatement statement(PackageFacts facts, KeyPair pair, String level, String approvalRef) {
        return new ProvenanceStatement(
                "0.1.0",
                facts.provenanceRef(),
                facts.packageId(),
                facts.moduleVersion(),
                level,
                subjectDigest(facts),
                ARTEFACT,
                EVIDENCE,
                approvalRef,
                keyId(pair),
                ISSUED_AT);
    }

    private static String pick(String field, String name, String value, String current) {
        return field.equals(name) ? value : current;
    }

    private static ProvenanceStatement alter(ProvenanceStatement statement, String field, String value) {
        return new ProvenanceStatement(
                pick(field, "statementVersion", value, statement.statementVersion()),
                pick(field, "statementRef", value, statement.statementRef()),
                pick(field, "packageId", value, statement.packageId()),
                pick(field, "moduleVersion", value, statement.moduleVersion()),
                pick(field, "trustLevel", value, statement.trustLevel()),
                pick(field, "subjectDigest", value, statement.subjectDigest()),
                pick(field, "artefactDigest", value, statement.artefactDigest()),
                pick(field, "releaseEvidenceRef", value, statement.releaseEvidenceRef()),
                pick(field, "ownerApprovalRef", value, statement.ownerApprovalRef()),
                pick(field, "keyId", value, statement.keyId()),
                pick(field, "issuedAt", value, statement.issuedAt()));
    }

    private static TrustAnchor anchor(KeyPair pair, String level, String status, String notBefore, String notAfter) {
        return new TrustAnchor(keyId(pair), "Ed25519", publicKey(pair), level, status, notBefore, notAfter);
    }

    private static TrustAnchor anchor(KeyPair pair, String level) {
        return anchor(pair, level, "active", NOT_BEFORE, null);
    }

    private static OwnerApproval approval(PackageFacts facts, String approvedAt) {
        return new OwnerApproval(APPROVAL, facts.packageId(), facts.moduleVersion(), subjectDigest(facts), approvedAt);
    }

    private static VerificationInput input(
            PackageFacts facts,
            ProvenanceStatement statement,
            DetachedSignature signature,
            List<TrustAnchor> anchors,
            List<OwnerApproval> approvals) {
        return new VerificationInput(
                facts,
                REGISTRY,
                MODULES,
                List.of(TUPLE),
                statement,
                signature,
                anchors,
                approvals,
                ARTEFACT,
                EVALUATED_AT);
    }

    private static VerificationInput firstParty(KeyPair pair, ProvenanceStatement statement, TrustAnchor anchor) {
        return input(validFacts(), statement, sign(pair, statement), List.of(anchor), List.of());
    }

    private static VerificationInput firstParty(KeyPair pair, TrustAnchor anchor) {
        return firstParty(pair, statement(validFacts(), pair, FIRST_PARTY, null), anchor);
    }

    private static VerificationInput approved(KeyPair pair, String approvalRef, List<OwnerApproval> approvals) {
        ProvenanceStatement statement = statement(validFacts(), pair, APPROVED, approvalRef);
        return input(validFacts(), statement, sign(pair, statement), List.of(anchor(pair, APPROVED)), approvals);
    }

    private static void assertVerified(String level, KeyPair pair, VerificationInput input) {
        ProvenanceResult result = VERIFIER.verify(input);
        assertEquals(List.of(), result.codes());
        assertEquals("VERIFIED", result.outcome());
        assertTrue(result.verified());
        assertEquals(level, result.trustLevel());
        assertEquals(keyId(pair), result.keyId());
        assertEquals(PACKAGE, result.packageId());
    }

    private static void assertUntrusted(List<String> codes, VerificationInput input) {
        ProvenanceResult result = VERIFIER.verify(input);
        assertEquals(codes, result.codes());
        assertEquals("UNTRUSTED", result.outcome());
        assertFalse(result.verified());
        assertNull(result.trustLevel());
        assertNull(result.keyId());
    }

    @Test
    void verifiesPlatformFirstPartyProvenanceAgainstASuppliedAnchor() {
        KeyPair pair = keyPair();
        VerificationInput input = firstParty(pair, anchor(pair, FIRST_PARTY));
        assertVerified(FIRST_PARTY, pair, input);
        assertEquals(VERIFIER.verify(input), VERIFIER.verify(input));

        ProvenanceStatement withUnusedApproval = statement(validFacts(), pair, FIRST_PARTY, APPROVAL);
        assertVerified(FIRST_PARTY, pair, firstParty(pair, withUnusedApproval, anchor(pair, FIRST_PARTY)));
    }

    @Test
    void verifiesAnApprovedModulePackageOnlyWithAMatchingOwnerApproval() {
        KeyPair pair = keyPair();
        OwnerApproval matching = approval(validFacts(), APPROVED_AT);
        assertVerified(APPROVED, pair, approved(pair, APPROVAL, List.of(matching)));
        assertVerified(APPROVED, pair, approved(pair, APPROVAL, List.of(matching, matching)));
        assertVerified(
                APPROVED, pair, approved(pair, APPROVAL, List.of(approval(validFacts(), "2026-12-19T12:00:00Z"))));

        assertUntrusted(List.of("OWNER_APPROVAL_MISSING"), approved(pair, null, List.of(matching)));
        assertUntrusted(List.of("OWNER_APPROVAL_MISSING"), approved(pair, APPROVAL, List.of()));
        assertUntrusted(
                List.of("OWNER_APPROVAL_MISSING"),
                approved(
                        pair,
                        APPROVAL,
                        List.of(new OwnerApproval(
                                "approval:other", PACKAGE, "0.1.0", subjectDigest(validFacts()), APPROVED_AT))));

        String digest = subjectDigest(validFacts());
        for (OwnerApproval mismatching : List.of(
                new OwnerApproval(APPROVAL, "authority.f01.platform.runtime.other", "0.1.0", digest, APPROVED_AT),
                new OwnerApproval(APPROVAL, PACKAGE, "0.2.0", digest, APPROVED_AT),
                new OwnerApproval(APPROVAL, PACKAGE, "0.1.0", "sha256:" + "0".repeat(64), APPROVED_AT),
                new OwnerApproval(APPROVAL, PACKAGE, "0.1.0", digest, "2026-12-19T12:00:01Z"),
                new OwnerApproval(APPROVAL, PACKAGE, "0.1.0", digest, "2026-12-19"),
                new OwnerApproval(APPROVAL, PACKAGE, "0.1.0", digest, null))) {
            assertUntrusted(List.of("OWNER_APPROVAL_MISMATCH"), approved(pair, APPROVAL, List.of(mismatching)));
        }
        assertUntrusted(
                List.of("OWNER_APPROVAL_MISMATCH"),
                approved(pair, APPROVAL, List.of(matching, approval(validFacts(), "2026-12-19T10:00:00Z"))));
    }

    @Test
    void reportsAMissingStatementAndAMissingSignature() {
        KeyPair pair = keyPair();
        List<TrustAnchor> anchors = List.of(anchor(pair, FIRST_PARTY));
        assertUntrusted(
                List.of("PROVENANCE_STATEMENT_MISSING", "SIGNATURE_MISSING"),
                input(validFacts(), null, null, anchors, List.of()));

        ProvenanceStatement statement = statement(validFacts(), pair, FIRST_PARTY, null);
        assertUntrusted(List.of("SIGNATURE_MISSING"), input(validFacts(), statement, null, anchors, List.of()));
        assertUntrusted(
                List.of("SIGNATURE_MISSING"),
                input(validFacts(), statement, new DetachedSignature("Ed25519", " "), anchors, List.of()));
        assertUntrusted(
                List.of("SIGNATURE_MISSING"),
                input(validFacts(), statement, new DetachedSignature("Ed25519", null), anchors, List.of()));
        assertUntrusted(
                List.of("PROVENANCE_STATEMENT_MISSING"),
                input(validFacts(), null, sign(pair, statement), anchors, List.of()));
    }

    @Test
    void invalidatesTheSignatureWhenAnySignedFieldIsAltered() {
        KeyPair pair = keyPair();
        ProvenanceStatement signed = statement(validFacts(), pair, FIRST_PARTY, null);
        DetachedSignature signature = sign(pair, signed);
        List<TrustAnchor> anchors = List.of(anchor(pair, FIRST_PARTY));
        Map<String, String> alterations = new LinkedHashMap<>();
        alterations.put("statementRef", "release:2026-12-20");
        alterations.put("packageId", "authority.f01.platform.runtime.other");
        alterations.put("moduleVersion", "0.1.1");
        alterations.put("trustLevel", APPROVED);
        alterations.put("subjectDigest", "sha256:" + "0".repeat(64));
        alterations.put("artefactDigest", "sha256:" + "0".repeat(64));
        alterations.put("releaseEvidenceRef", "evidence:release/other");
        alterations.put("ownerApprovalRef", APPROVAL);
        alterations.put("issuedAt", "2026-12-19T08:00:01Z");
        for (Map.Entry<String, String> alteration : alterations.entrySet()) {
            ProvenanceResult result = VERIFIER.verify(input(
                    validFacts(),
                    alter(signed, alteration.getKey(), alteration.getValue()),
                    signature,
                    anchors,
                    List.of()));
            assertEquals("UNTRUSTED", result.outcome(), alteration.getKey());
            assertTrue(result.codes().contains("SIGNATURE_INVALID"), alteration.getKey());
        }
        assertUntrusted(
                List.of("SIGNATURE_INVALID"),
                input(
                        validFacts(),
                        alter(signed, "releaseEvidenceRef", "evidence:release/other"),
                        signature,
                        anchors,
                        List.of()));
        assertUntrusted(
                List.of("TRUST_ANCHOR_UNKNOWN"),
                input(validFacts(), alter(signed, "keyId", "0".repeat(64)), signature, anchors, List.of()));
    }

    @Test
    void rejectsASignatureMadeWithAnotherKeyOrUnderAnotherDomainTag() {
        KeyPair trusted = keyPair();
        KeyPair other = keyPair();
        ProvenanceStatement statement = statement(validFacts(), trusted, FIRST_PARTY, null);
        List<TrustAnchor> anchors = List.of(anchor(trusted, FIRST_PARTY));
        assertUntrusted(
                List.of("SIGNATURE_INVALID"),
                input(validFacts(), statement, sign(other, statement), anchors, List.of()));
        for (String tag : List.of(SUBJECT_TAG, "authority-pro/backup-manifest/0.1.0", "")) {
            assertUntrusted(
                    List.of("SIGNATURE_INVALID"),
                    input(validFacts(), statement, sign(trusted, tag, statement), anchors, List.of()));
        }
    }

    @Test
    void rejectsMalformedSignatures() {
        KeyPair pair = keyPair();
        ProvenanceStatement statement = statement(validFacts(), pair, FIRST_PARTY, null);
        List<TrustAnchor> anchors = List.of(anchor(pair, FIRST_PARTY));
        String valid = sign(pair, statement).value();
        assertUntrusted(
                List.of("SIGNATURE_ALGORITHM_UNSUPPORTED"),
                input(validFacts(), statement, new DetachedSignature("RSA", valid), anchors, List.of()));
        assertUntrusted(
                List.of("SIGNATURE_ALGORITHM_UNSUPPORTED"),
                input(validFacts(), statement, new DetachedSignature(null, valid), anchors, List.of()));
        for (String malformed : List.of(
                "***", Base64.getEncoder().encodeToString(new byte[63]), valid.substring(0, valid.length() - 2))) {
            assertUntrusted(
                    List.of("SIGNATURE_INVALID"),
                    input(validFacts(), statement, new DetachedSignature("Ed25519", malformed), anchors, List.of()));
        }
        assertUntrusted(
                List.of("SIZE_LIMIT_EXCEEDED"),
                input(validFacts(), statement, new DetachedSignature("Ed25519", "A".repeat(200)), anchors, List.of()));
    }

    @Test
    void trustsNothingWithoutAKnownAnchor() {
        KeyPair pair = keyPair();
        KeyPair other = keyPair();
        ProvenanceStatement statement = statement(validFacts(), pair, FIRST_PARTY, null);
        DetachedSignature signature = sign(pair, statement);
        assertUntrusted(
                List.of("TRUST_ANCHOR_UNKNOWN"), input(validFacts(), statement, signature, List.of(), List.of()));
        assertUntrusted(
                List.of("TRUST_ANCHOR_UNKNOWN"),
                input(validFacts(), statement, signature, List.of(anchor(other, FIRST_PARTY)), List.of()));
        TrustAnchor wrongKeyId =
                new TrustAnchor(keyId(other), "Ed25519", publicKey(pair), FIRST_PARTY, "active", NOT_BEFORE, null);
        assertUntrusted(
                List.of("TRUST_ANCHOR_UNKNOWN"),
                input(validFacts(), statement, signature, List.of(wrongKeyId), List.of()));
    }

    @Test
    void rejectsInvalidTrustAnchors() {
        KeyPair pair = keyPair();
        KeyPair other = keyPair();
        String id = keyId(pair);
        String key = publicKey(pair);
        List<TrustAnchor> invalid = new ArrayList<>();
        invalid.add(new TrustAnchor(id, "Ed25519", publicKey(other), FIRST_PARTY, "active", NOT_BEFORE, null));
        invalid.add(new TrustAnchor(id, "RSA", key, FIRST_PARTY, "active", NOT_BEFORE, null));
        invalid.add(new TrustAnchor(id, null, key, FIRST_PARTY, "active", NOT_BEFORE, null));
        invalid.add(new TrustAnchor(id, "Ed25519", "not base64!", FIRST_PARTY, "active", NOT_BEFORE, null));
        invalid.add(new TrustAnchor(id, "Ed25519", null, FIRST_PARTY, "active", NOT_BEFORE, null));
        invalid.add(new TrustAnchor(id, "Ed25519", key, "third-party", "active", NOT_BEFORE, null));
        invalid.add(new TrustAnchor(id, "Ed25519", key, FIRST_PARTY, "suspended", NOT_BEFORE, null));
        invalid.add(new TrustAnchor(id, "Ed25519", key, FIRST_PARTY, null, NOT_BEFORE, null));
        invalid.add(new TrustAnchor(id, "Ed25519", key, FIRST_PARTY, "active", "2026-01-01", null));
        invalid.add(new TrustAnchor(id, "Ed25519", key, FIRST_PARTY, "active", null, null));
        invalid.add(new TrustAnchor(id, "Ed25519", key, FIRST_PARTY, "active", NOT_BEFORE, "2026-12-31"));
        invalid.add(new TrustAnchor(id, "Ed25519", key, FIRST_PARTY, "active", NOT_BEFORE, "2025-12-31T00:00:00Z"));
        for (TrustAnchor anchor : invalid) {
            assertUntrusted(List.of("TRUST_ANCHOR_INVALID"), firstParty(pair, anchor));
        }

        ProvenanceStatement statement = statement(validFacts(), pair, FIRST_PARTY, null);
        DetachedSignature signature = sign(pair, statement);
        TrustAnchor active = anchor(pair, FIRST_PARTY);
        TrustAnchor revoked = anchor(pair, FIRST_PARTY, "revoked", NOT_BEFORE, null);
        assertUntrusted(
                List.of("TRUST_ANCHOR_INVALID"),
                input(validFacts(), statement, signature, List.of(active, revoked), List.of()));
        assertVerified(
                FIRST_PARTY, pair, input(validFacts(), statement, signature, List.of(active, active), List.of()));
        assertUntrusted(
                List.of("SIZE_LIMIT_EXCEEDED", "TRUST_ANCHOR_INVALID"),
                firstParty(
                        pair,
                        new TrustAnchor(id, "Ed25519", "A".repeat(200), FIRST_PARTY, "active", NOT_BEFORE, null)));

        byte[] notAKey = new byte[44];
        String notAKeyId = sha256Hex(notAKey);
        ProvenanceStatement unparseable = alter(statement, "keyId", notAKeyId);
        TrustAnchor unparseableAnchor = new TrustAnchor(
                notAKeyId,
                "Ed25519",
                Base64.getEncoder().encodeToString(notAKey),
                FIRST_PARTY,
                "active",
                NOT_BEFORE,
                null);
        assertUntrusted(
                List.of("TRUST_ANCHOR_INVALID"),
                input(validFacts(), unparseable, sign(pair, unparseable), List.of(unparseableAnchor), List.of()));
    }

    @Test
    void aRevokedAnchorVerifiesNothingWhateverTheDates() {
        KeyPair pair = keyPair();
        assertUntrusted(
                List.of("TRUST_ANCHOR_REVOKED"),
                firstParty(pair, anchor(pair, FIRST_PARTY, "revoked", NOT_BEFORE, null)));
        assertUntrusted(
                List.of("TRUST_ANCHOR_REVOKED"),
                firstParty(pair, anchor(pair, FIRST_PARTY, "revoked", NOT_BEFORE, "2027-01-01T00:00:00Z")));
    }

    @Test
    void enforcesTheAnchorWindowOnTheIssueDate() {
        KeyPair pair = keyPair();
        assertUntrusted(
                List.of("TRUST_ANCHOR_OUT_OF_WINDOW"),
                firstParty(pair, anchor(pair, FIRST_PARTY, "active", "2026-12-19T08:00:01Z", null)));
        assertUntrusted(
                List.of("TRUST_ANCHOR_OUT_OF_WINDOW"),
                firstParty(pair, anchor(pair, FIRST_PARTY, "active", NOT_BEFORE, "2026-12-19T07:59:59Z")));
        assertVerified(FIRST_PARTY, pair, firstParty(pair, anchor(pair, FIRST_PARTY, "active", ISSUED_AT, ISSUED_AT)));
    }

    @Test
    void bindsOneAnchorToOneAdmittedTrustLevel() {
        KeyPair pair = keyPair();
        assertUntrusted(List.of("TRUST_LEVEL_MISMATCH"), firstParty(pair, anchor(pair, APPROVED)));

        ProvenanceStatement approved = statement(validFacts(), pair, APPROVED, APPROVAL);
        assertUntrusted(
                List.of("TRUST_LEVEL_MISMATCH"),
                input(
                        validFacts(),
                        approved,
                        sign(pair, approved),
                        List.of(anchor(pair, FIRST_PARTY)),
                        List.of(approval(validFacts(), APPROVED_AT))));

        ProvenanceStatement thirdParty = statement(validFacts(), pair, "third-party", null);
        assertUntrusted(
                List.of("TRUST_LEVEL_MISMATCH", "TRUST_LEVEL_NOT_ADMITTED"),
                firstParty(pair, thirdParty, anchor(pair, FIRST_PARTY)));
    }

    @Test
    void bindsTheStatementToThePackageSubjectAndTheObservedArtefact() {
        KeyPair pair = keyPair();
        ProvenanceStatement statement = statement(validFacts(), pair, FIRST_PARTY, null);
        DetachedSignature signature = sign(pair, statement);
        List<TrustAnchor> anchors = List.of(anchor(pair, FIRST_PARTY));

        assertVerified(
                FIRST_PARTY,
                pair,
                input(facts(List.of(BETA, ALPHA), PROVENANCE), statement, signature, anchors, List.of()));
        assertUntrusted(
                List.of("SUBJECT_DIGEST_MISMATCH"),
                input(facts(List.of(ALPHA), PROVENANCE), statement, signature, anchors, List.of()));
        assertUntrusted(
                List.of("PROVENANCE_REF_MISMATCH"),
                input(facts(List.of(ALPHA, BETA), "release:other"), statement, signature, anchors, List.of()));

        ProvenanceStatement forOtherPackage = alter(statement, "packageId", "authority.f01.platform.runtime.other");
        assertUntrusted(
                List.of("SUBJECT_DIGEST_MISMATCH"),
                input(validFacts(), forOtherPackage, sign(pair, forOtherPackage), anchors, List.of()));

        for (Map.Entry<String, List<String>> observed : Map.of(
                        "sha256:" + "cd".repeat(32),
                        List.of("ARTEFACT_DIGEST_MISMATCH"),
                        "",
                        List.of("ARTEFACT_DIGEST_UNOBSERVED"),
                        "sha256:XYZ",
                        List.of("INVALID_RECORD"))
                .entrySet()) {
            assertUntrusted(
                    observed.getValue(),
                    new VerificationInput(
                            validFacts(),
                            REGISTRY,
                            MODULES,
                            List.of(TUPLE),
                            statement,
                            signature,
                            anchors,
                            List.of(),
                            observed.getKey(),
                            EVALUATED_AT));
        }
        assertUntrusted(
                List.of("ARTEFACT_DIGEST_UNOBSERVED"),
                new VerificationInput(
                        validFacts(),
                        REGISTRY,
                        MODULES,
                        List.of(TUPLE),
                        statement,
                        signature,
                        anchors,
                        List.of(),
                        null,
                        EVALUATED_AT));
    }

    @Test
    void rejectsAStatementIssuedAfterTheEvaluationInstant() {
        KeyPair pair = keyPair();
        ProvenanceStatement statement = statement(validFacts(), pair, FIRST_PARTY, null);
        VerificationInput future = new VerificationInput(
                validFacts(),
                REGISTRY,
                MODULES,
                List.of(TUPLE),
                statement,
                sign(pair, statement),
                List.of(anchor(pair, FIRST_PARTY)),
                List.of(),
                ARTEFACT,
                Instant.parse("2026-12-19T07:59:59Z"));
        assertUntrusted(List.of("STATEMENT_DATE_FUTURE"), future);

        for (String spelling : List.of("2026-12-18T24:00:00Z", "2026-12-18T23:59:60Z", "2026-02-30T08:00:00Z")) {
            ProvenanceStatement nonCanonical = alter(statement, "issuedAt", spelling);
            assertUntrusted(List.of("INVALID_RECORD"), firstParty(pair, nonCanonical, anchor(pair, FIRST_PARTY)));
        }
    }

    @Test
    void neverAcceptsAPackageThatDoesNotPassValidationItself() {
        KeyPair pair = keyPair();
        List<TrustAnchor> anchors = List.of(anchor(pair, FIRST_PARTY));
        PackageFacts unknownRecord = facts(List.of("authority.f01.platform.runtime.absent"), PROVENANCE);
        ProvenanceStatement statement = statement(unknownRecord, pair, FIRST_PARTY, null);
        assertUntrusted(
                List.of("PACKAGE_NOT_VALIDATED"),
                input(unknownRecord, statement, sign(pair, statement), anchors, List.of()));

        PackageFacts claimedPass = new PackageFacts(
                PACKAGE,
                "0.1.0",
                "runtime",
                List.of("authority.f01.platform.runtime.absent"),
                List.of(ALPHA + "@0.1.0"),
                List.of(TUPLE.ref()),
                List.of("platform.inventory"),
                PROVENANCE,
                "PASS",
                List.of());
        assertUntrusted(
                List.of("PACKAGE_NOT_VALIDATED"),
                input(claimedPass, statement, sign(pair, statement), anchors, List.of()));

        ProvenanceStatement valid = statement(validFacts(), pair, FIRST_PARTY, null);
        assertUntrusted(
                List.of("PACKAGE_NOT_VALIDATED"),
                new VerificationInput(
                        validFacts(),
                        CapabilityRegistry.unavailable("OVERSIZED"),
                        MODULES,
                        List.of(TUPLE),
                        valid,
                        sign(pair, valid),
                        anchors,
                        List.of(),
                        ARTEFACT,
                        EVALUATED_AT));

        ProvenanceResult noFacts = VERIFIER.verify(input(null, valid, sign(pair, valid), anchors, List.of()));
        assertEquals(List.of("INVALID_RECORD", "PACKAGE_NOT_VALIDATED", "SUBJECT_DIGEST_MISMATCH"), noFacts.codes());
        assertNull(noFacts.packageId());
        assertFalse(noFacts.verified());
    }

    @Test
    void failsClosedOnMalformedOversizedAndProhibitedContent() {
        KeyPair pair = keyPair();
        TrustAnchor anchor = anchor(pair, FIRST_PARTY);
        ProvenanceStatement statement = statement(validFacts(), pair, FIRST_PARTY, null);

        ProvenanceResult nullInput = VERIFIER.verify(null);
        assertEquals(List.of("INVALID_RECORD"), nullInput.codes());
        assertEquals("UNTRUSTED", nullInput.outcome());
        assertNull(nullInput.packageId());

        Map<String, String> malformed = new LinkedHashMap<>();
        malformed.put("statementVersion", "0.2.0");
        malformed.put("statementRef", " ");
        malformed.put("moduleVersion", "0.1");
        malformed.put("trustLevel", "Platform");
        malformed.put("subjectDigest", "sha256:XYZ");
        malformed.put("artefactDigest", "md5:" + "0".repeat(32));
        malformed.put("ownerApprovalRef", " ");
        malformed.put("keyId", "ABCDEF");
        malformed.put("issuedAt", "2026-02-30T00:00:00Z");
        for (Map.Entry<String, String> entry : malformed.entrySet()) {
            ProvenanceStatement altered = alter(statement, entry.getKey(), entry.getValue());
            ProvenanceResult result = VERIFIER.verify(firstParty(pair, altered, anchor));
            assertEquals(List.of("INVALID_RECORD"), result.codes(), entry.getKey());
            assertEquals("UNTRUSTED", result.outcome(), entry.getKey());
        }
        assertUntrusted(
                List.of("INVALID_RECORD"), firstParty(pair, alter(statement, "releaseEvidenceRef", null), anchor));
        assertUntrusted(
                List.of("INVALID_RECORD", "SIZE_LIMIT_EXCEEDED"),
                firstParty(pair, alter(statement, "releaseEvidenceRef", "x".repeat(300)), anchor));
        assertUntrusted(
                List.of("INVALID_RECORD", "UNSUPPORTED_PACKAGE_CONTENT"),
                firstParty(pair, alter(statement, "releaseEvidenceRef", "release:<script"), anchor));
        assertUntrusted(
                List.of("UNSUPPORTED_PACKAGE_CONTENT"),
                firstParty(pair, alter(statement, "releaseEvidenceRef", "class:loader"), anchor));

        DetachedSignature signature = sign(pair, statement);
        assertUntrusted(
                List.of("INVALID_RECORD"),
                new VerificationInput(
                        validFacts(),
                        REGISTRY,
                        MODULES,
                        List.of(TUPLE),
                        statement,
                        signature,
                        List.of(anchor),
                        List.of(),
                        ARTEFACT,
                        null));
        assertUntrusted(
                List.of("INVALID_RECORD", "TRUST_ANCHOR_UNKNOWN"),
                input(validFacts(), statement, signature, null, List.of()));
        assertUntrusted(List.of("INVALID_RECORD"), input(validFacts(), statement, signature, List.of(anchor), null));
        List<TrustAnchor> withNull = new ArrayList<>();
        withNull.add(null);
        withNull.add(anchor);
        assertUntrusted(List.of("INVALID_RECORD"), input(validFacts(), statement, signature, withNull, List.of()));
        assertUntrusted(
                List.of("SIZE_LIMIT_EXCEEDED", "TRUST_ANCHOR_UNKNOWN"),
                input(validFacts(), statement, signature, Collections.nCopies(257, anchor), List.of()));
    }

    @Test
    void isDeterministicNeverMutatesInputsAndNeverReportsAnExecutableRight() {
        KeyPair pair = keyPair();
        KeyPair other = keyPair();
        ProvenanceStatement statement = statement(validFacts(), pair, APPROVED, APPROVAL);
        DetachedSignature signature = sign(pair, statement);
        TrustAnchor trusted = anchor(pair, APPROVED);
        TrustAnchor unrelated = anchor(other, FIRST_PARTY);
        OwnerApproval matching = approval(validFacts(), APPROVED_AT);
        OwnerApproval unrelatedApproval =
                new OwnerApproval("approval:other", PACKAGE, "0.1.0", subjectDigest(validFacts()), APPROVED_AT);

        List<TrustAnchor> anchors = new ArrayList<>(List.of(trusted, unrelated));
        List<OwnerApproval> approvals = new ArrayList<>(List.of(matching, unrelatedApproval));
        VerificationInput forward = input(validFacts(), statement, signature, anchors, approvals);
        VerificationInput reordered = input(
                validFacts(), statement, signature, List.of(unrelated, trusted), List.of(unrelatedApproval, matching));
        ProvenanceResult result = VERIFIER.verify(forward);
        assertTrue(result.verified());
        assertEquals(result, VERIFIER.verify(reordered));
        assertEquals(result, VERIFIER.verify(forward));
        assertEquals(List.of(trusted, unrelated), anchors);
        assertEquals(List.of(matching, unrelatedApproval), approvals);

        anchors.clear();
        approvals.clear();
        assertEquals(result, VERIFIER.verify(forward));

        String rendered = result.toString();
        assertFalse(rendered.contains(signature.value()));
        assertFalse(rendered.contains(trusted.publicKey()));
        for (RecordComponent component : ProvenanceResult.class.getRecordComponents()) {
            assertNotEquals("executable", component.getName());
            assertNotEquals(boolean.class, component.getType());
        }
    }

    @Test
    void refusesNullSubjectElementsAndLeadingZeroModuleVersionsWithoutThrowing() {
        KeyPair pair = keyPair();
        ProvenanceStatement validStatement = statement(validFacts(), pair, FIRST_PARTY, null);
        DetachedSignature validSignature = sign(pair, validStatement);
        TrustAnchor anchor = anchor(pair, FIRST_PARTY);

        PackageFacts malformedFacts = new PackageFacts(
                PACKAGE,
                "0.1.0",
                "runtime",
                Arrays.asList((String) null),
                List.of(ALPHA + "@0.1.0"),
                List.of(TUPLE.ref()),
                List.of("platform.inventory"),
                PROVENANCE,
                null,
                null);
        assertUntrusted(
                List.of("PACKAGE_NOT_VALIDATED", "SUBJECT_DIGEST_MISMATCH"),
                input(malformedFacts, validStatement, validSignature, List.of(anchor), List.of()));

        ProvenanceStatement leadingZero = alter(validStatement, "moduleVersion", "01.0.0");
        assertUntrusted(
                List.of("INVALID_RECORD"),
                input(validFacts(), leadingZero, sign(pair, leadingZero), List.of(anchor), List.of()));
    }
}
