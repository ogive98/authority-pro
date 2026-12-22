package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.ProvenanceVerifier;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.DetachedSignature;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.OwnerApproval;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.ProvenanceStatement;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.TrustAnchor;
import com.authoritypro.platform.runtime.application.TechnicalPackageValidator.PackageFacts;
import com.authoritypro.release.ReleaseAnchorFile;
import com.authoritypro.release.ReleaseApprovalRecords;
import com.authoritypro.release.ReleaseGateException;
import com.authoritypro.release.ReleaseVerificationGate;
import com.authoritypro.release.ReleaseVerificationGate.GateResult;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Level C P1/P4/P5/P6 release verification gate: the gate observes the artefact digest from its
 * bytes, reads the platform anchors, the owner approval records and the release ledger, and admits
 * only a {@code VERIFIED} statement with no rollback code. Test-only ephemeral keys and temporary
 * repositories; no real anchor, key, signature or signed artefact.
 */
class ReleaseVerificationGateTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();
    private static final String PACKAGE = "authority.f01.platform.runtime.package";
    private static final String MODULE = "runtime";
    private static final String PROVENANCE = "evidence:release/2026-12-21";
    private static final String ISSUED_AT = "2026-12-21T08:00:00Z";
    private static final String EVALUATED_AT = "2026-12-21T12:00:00Z";
    private static final String APPROVED_AT = "2026-12-21T09:00:00Z";
    private static final String NOT_BEFORE = "2026-01-01T00:00:00Z";
    private static final String APPROVAL = "approval:release/2026-12-21";
    private static final String SUBJECT_TAG = "authority-pro/level-c/package-subject/0.1.0";
    private static final String STATEMENT_TAG = "authority-pro/level-c/provenance-statement/0.1.0";

    @TempDir
    Path repository;

    private KeyPair pair;
    private Path artefact;
    private String artefactDigest;

    @BeforeEach
    void prepare() throws IOException {
        pair = keyPair();
        Files.createDirectories(repository.resolve("release/approvals"));
        writeAnchors(anchor(pair, "platform-first-party", "active", NOT_BEFORE, null));
        writeLedger("[]");
        artefact = repository.resolve("artefact.jar");
        Files.writeString(artefact, "release-artefact-bytes");
        artefactDigest = digestOf("release-artefact-bytes");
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

    private static String digestOf(String content) {
        return "sha256:" + sha256Hex(content.getBytes(StandardCharsets.UTF_8));
    }

    private static String keyId(KeyPair pair) {
        return sha256Hex(pair.getPublic().getEncoded());
    }

    private static String publicKey(KeyPair pair) {
        return Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());
    }

    private static String quoted(String value) {
        return "\"" + value + "\"";
    }

    private static String anchor(KeyPair pair, String level, String status, String notBefore, String notAfter) {
        return "{\"keyId\":" + quoted(keyId(pair)) + ",\"algorithm\":\"Ed25519\",\"publicKey\":"
                + quoted(publicKey(pair))
                + ",\"trustLevel\":" + quoted(level) + ",\"status\":" + quoted(status) + ",\"notBefore\""
                + ":" + quoted(notBefore) + ",\"notAfter\":" + (notAfter == null ? "null" : quoted(notAfter)) + "}";
    }

    private void writeAnchors(String... anchors) {
        String document = "{\"trustAnchorsVersion\":\"" + ReleaseAnchorFile.ANCHORS_VERSION + "\",\"anchors\":["
                + String.join(",", anchors) + "]}";
        write("release/trust-anchors.json", document);
    }

    private void writeLedger(String entries) {
        write("release/release-ledger.json", "{\"releaseLedgerVersion\":\"0.1.0\",\"entries\":" + entries + "}");
    }

    private void write(String relative, String content) {
        try {
            Files.writeString(repository.resolve(relative), content);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    private static PackageFacts facts(String moduleVersion) {
        return new PackageFacts(
                PACKAGE, moduleVersion, MODULE, List.of(), List.of(), List.of(), List.of(), PROVENANCE, null, null);
    }

    private static void field(DataOutputStream out, String value) throws IOException {
        byte[] content = value == null ? new byte[0] : value.getBytes(StandardCharsets.UTF_8);
        out.writeInt(content.length);
        out.write(content);
    }

    /** Independent re-implementation of the subject encoding, used as the test oracle. */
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

    private static byte[] payload(ProvenanceStatement statement) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            field(out, STATEMENT_TAG);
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

    private static DetachedSignature sign(KeyPair pair, ProvenanceStatement statement) {
        try {
            Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(pair.getPrivate());
            signer.update(payload(statement));
            return new DetachedSignature("Ed25519", Base64.getEncoder().encodeToString(signer.sign()));
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    private static ProvenanceStatement statement(
            PackageFacts facts, KeyPair pair, String level, String approvalRef, String artefactDigest) {
        return new ProvenanceStatement(
                "0.1.0",
                facts.provenanceRef(),
                facts.packageId(),
                facts.moduleVersion(),
                level,
                subjectDigest(facts),
                artefactDigest,
                "evidence:release/2026-12-21",
                approvalRef,
                keyId(pair),
                ISSUED_AT);
    }

    private Path requestFile(String level, String approvalRef) {
        return requestFile(facts("0.1.0"), level, approvalRef);
    }

    private Path requestFile(PackageFacts facts, String level, String approvalRef) {
        ProvenanceStatement statement = statement(facts, pair, level, approvalRef, artefactDigest);
        Path statementFile = repository.resolve("statement.json");
        Path signatureFile = repository.resolve("signature.json");
        try {
            Files.writeString(statementFile, MAPPER.writeValueAsString(statement));
            Files.writeString(signatureFile, MAPPER.writeValueAsString(sign(statement)));
        } catch (IOException unwritable) {
            throw new UncheckedIOException(unwritable);
        }
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("requestVersion", ReleaseVerificationGate.GATE_VERSION);
        request.put("packageFacts", factsDocument(facts));
        request.put("artefactFile", artefact.toAbsolutePath().toString());
        request.put("statementFile", statementFile.toAbsolutePath().toString());
        request.put("signatureFile", signatureFile.toAbsolutePath().toString());
        request.put("evaluatedAt", EVALUATED_AT);
        Path requestFile = repository.resolve("request.json");
        write("request.json", writeValue(request));
        return requestFile;
    }

    private static Map<String, Object> factsDocument(PackageFacts facts) {
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("packageId", facts.packageId());
        document.put("moduleVersion", facts.moduleVersion());
        document.put("manifestRef", facts.manifestRef());
        document.put("catalogueRecordRefs", facts.catalogueRecordRefs());
        document.put("dependencyRefs", facts.dependencyRefs());
        document.put("compatibilityTupleRefs", facts.compatibilityTupleRefs());
        document.put("uiContributionRefs", facts.uiContributionRefs());
        document.put("provenanceRef", facts.provenanceRef());
        return document;
    }

    private DetachedSignature sign(ProvenanceStatement statement) {
        return sign(pair, statement);
    }

    private static String writeValue(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (RuntimeException unwritable) {
            throw new IllegalStateException(unwritable);
        }
    }

    private void writeApproval(String approvalRef, String subjectDigest) {
        String record = "{\"approvalRef\":" + quoted(approvalRef) + ",\"packageId\":" + quoted(PACKAGE)
                + ",\"moduleVersion\":\"0.1.0\",\"subjectDigest\":" + quoted(subjectDigest) + ",\"approvedAt\":"
                + quoted(APPROVED_AT) + "}";
        write("release/approvals/" + approvalRef.replace(':', '-').replace('/', '-') + ".json", record);
    }

    private static void assertRefused(String code, Runnable action) {
        ReleaseGateException refusal = assertThrows(ReleaseGateException.class, action::run);
        assertEquals(code, refusal.code());
    }

    @Test
    void admitsAVerifiedFirstPartyArtefactAndObservesItsDigestFromBytes() {
        GateResult result = ReleaseVerificationGate.run(repository, requestFile("platform-first-party", null));
        assertTrue(result.admitted(), () -> "codes=" + result.codes());
        assertEquals(List.of(), result.codes());
        assertEquals(PACKAGE, result.packageId());
        assertEquals("platform-first-party", result.trustLevel());
        assertEquals(keyId(pair), result.keyId());
        assertEquals(artefactDigest, result.artefactDigest());
        assertEquals(
                "RELEASE_ADMITTED packageId=" + PACKAGE + " trustLevel=platform-first-party keyId=" + keyId(pair)
                        + " artefactDigest=" + artefactDigest,
                result.output());
        assertEquals(result, ReleaseVerificationGate.run(repository, requestFile("platform-first-party", null)));
    }

    @Test
    void refusesAfterTheArtefactBytesChangeAfterSigning() {
        Path request = requestFile("platform-first-party", null);
        write("artefact.jar", "release-artefact-bytes-tampered");
        GateResult result = ReleaseVerificationGate.run(repository, request);
        assertFalse(result.admitted());
        assertTrue(
                result.codes().contains(ProvenanceVerifier.ARTEFACT_DIGEST_MISMATCH), () -> "codes=" + result.codes());
        assertEquals(digestOf("release-artefact-bytes-tampered"), result.artefactDigest());
        assertTrue(result.output().startsWith("RELEASE_REFUSED codes="));
    }

    @Test
    void approvedModulePackageAdmitsOnlyWithAMatchingApprovalRecord() {
        pair = keyPair();
        writeAnchors(anchor(pair, "approved-module-package", "active", NOT_BEFORE, null));
        GateResult missing = ReleaseVerificationGate.run(repository, requestFile("approved-module-package", APPROVAL));
        assertEquals(List.of(ProvenanceVerifier.OWNER_APPROVAL_MISSING), missing.codes());
        writeApproval(APPROVAL, subjectDigest(facts("0.1.0")));
        GateResult admitted = ReleaseVerificationGate.run(repository, requestFile("approved-module-package", APPROVAL));
        assertTrue(admitted.admitted(), () -> "codes=" + admitted.codes());
        assertEquals("approved-module-package", admitted.trustLevel());
        writeApproval(APPROVAL, "sha256:" + "0".repeat(64));
        GateResult mismatch = ReleaseVerificationGate.run(repository, requestFile("approved-module-package", APPROVAL));
        assertEquals(List.of(ProvenanceVerifier.OWNER_APPROVAL_MISMATCH), mismatch.codes());
        try {
            Files.delete(repository.resolve(
                    "release/approvals/" + APPROVAL.replace(':', '-').replace('/', '-') + ".json"));
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        GateResult withdrawn =
                ReleaseVerificationGate.run(repository, requestFile("approved-module-package", APPROVAL));
        assertEquals(List.of(ProvenanceVerifier.OWNER_APPROVAL_MISSING), withdrawn.codes());
    }

    @Test
    void refusesInvalidAnchorFilesWithBoundedCodes() {
        KeyPair first = keyPair();
        KeyPair second = keyPair();
        write("release/trust-anchors.json", "{\"trustAnchorsVersion\":\"9.9.9\",\"anchors\":[]}");
        assertRefused(
                "ANCHORS_VERSION_UNSUPPORTED",
                () -> ReleaseVerificationGate.run(repository, requestFile("platform-first-party", null)));
        writeAnchors(
                anchor(first, "platform-first-party", "active", "2026-01-01T00:00:00Z", "2026-02-01T00:00:00Z"),
                anchor(second, "platform-first-party", "active", "2026-03-01T00:00:00Z", null));
        assertRefused(
                "ROTATION_GAP",
                () -> ReleaseVerificationGate.run(repository, requestFile("platform-first-party", null)));
        write("release/trust-anchors.json", "{\"trustAnchorsVersion\":\"0.1.0\",\"anchors\":[],\"note\":\"x\"}");
        assertRefused(
                "UNKNOWN_FIELD",
                () -> ReleaseVerificationGate.run(repository, requestFile("platform-first-party", null)));
    }

    @Test
    void refusesDowngradesAndChangedDigestsAgainstTheReleaseLedger() {
        writeLedger("[{\"packageId\":" + quoted(PACKAGE) + ",\"moduleVersion\":\"0.2.0\",\"subjectDigest\":"
                + quoted(subjectDigest(facts("0.2.0"))) + "}]");
        GateResult downgrade = ReleaseVerificationGate.run(repository, requestFile("platform-first-party", null));
        assertEquals(List.of(ProvenanceVerifier.PROVENANCE_ROLLBACK), downgrade.codes());
        writeLedger("[{\"packageId\":" + quoted(PACKAGE) + ",\"moduleVersion\":\"0.2.0\",\"subjectDigest\":"
                + quoted("sha256:" + "0".repeat(64)) + "}]");
        GateResult changed =
                ReleaseVerificationGate.run(repository, requestFile(facts("0.2.0"), "platform-first-party", null));
        assertEquals(List.of(ProvenanceVerifier.PROVENANCE_ROLLBACK), changed.codes());
        GateResult forward =
                ReleaseVerificationGate.run(repository, requestFile(facts("0.3.0"), "platform-first-party", null));
        assertTrue(forward.admitted(), () -> "codes=" + forward.codes());
    }

    @Test
    void refusesMissingOrInvalidLedgerFiles() {
        Path request = requestFile("platform-first-party", null);
        try {
            Files.delete(repository.resolve("release/release-ledger.json"));
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        assertRefused("LEDGER_MISSING", () -> ReleaseVerificationGate.run(repository, request));
        write("release/release-ledger.json", "{");
        assertRefused("LEDGER_INVALID_JSON", () -> ReleaseVerificationGate.run(repository, request));
    }

    @Test
    void cliRefusesInvalidArgumentsAndPrintsOnlyBoundedOutcomes() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int missing = ReleaseVerificationGate.execute(
                new String[] {
                    "--request", requestFile("platform-first-party", null).toString()
                },
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
        assertEquals(2, missing);
        assertEquals("", out.toString(StandardCharsets.UTF_8));
        assertEquals(
                "RELEASE_REFUSED ARGUMENTS_INVALID",
                err.toString(StandardCharsets.UTF_8).trim());

        out.reset();
        err.reset();
        Path request = requestFile("platform-first-party", null);
        int admitted = ReleaseVerificationGate.execute(
                new String[] {"--repository", repository.toAbsolutePath().toString(), "--request", request.toString()},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
        assertEquals(0, admitted);
        assertTrue(out.toString(StandardCharsets.UTF_8).startsWith("RELEASE_ADMITTED packageId="));
        assertFalse(out.toString(StandardCharsets.UTF_8).contains(publicKey(pair)));
        assertEquals("", err.toString(StandardCharsets.UTF_8));

        out.reset();
        err.reset();
        write("artefact.jar", "tampered");
        int refused = ReleaseVerificationGate.execute(
                new String[] {"--repository", repository.toAbsolutePath().toString(), "--request", request.toString()},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
        assertEquals(2, refused);
        assertEquals("", out.toString(StandardCharsets.UTF_8));
        assertTrue(err.toString(StandardCharsets.UTF_8).startsWith("RELEASE_REFUSED codes="));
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
    void gateVocabularyMatchesTheVerifierAndTheOfflineAnchorTool() {
        String tool = read(locate("../tools/release-trust-anchors.mjs", "tools/release-trust-anchors.mjs"));
        String gate = read(locate(
                "../backend/src/main/java/com/authoritypro/release/ReleaseVerificationGate.java",
                "backend/src/main/java/com/authoritypro/release/ReleaseVerificationGate.java"));
        String anchorSource = read(locate(
                "../backend/src/main/java/com/authoritypro/release/ReleaseAnchorFile.java",
                "backend/src/main/java/com/authoritypro/release/ReleaseAnchorFile.java"));
        String ledgerSource = read(locate(
                "../backend/src/main/java/com/authoritypro/release/ReleaseLedger.java",
                "backend/src/main/java/com/authoritypro/release/ReleaseLedger.java"));
        String verifier = read(locate(
                "src/main/java/com/authoritypro/platform/runtime/application/ProvenanceVerifier.java",
                "backend/src/main/java/com/authoritypro/platform/runtime/application/ProvenanceVerifier.java"));
        assertEquals("PROVENANCE_ROLLBACK", ProvenanceVerifier.PROVENANCE_ROLLBACK);
        assertTrue(ledgerSource.contains("ProvenanceVerifier.PROVENANCE_ROLLBACK"));
        assertEquals(ReleaseAnchorFile.ANCHORS_VERSION, "0.1.0");
        assertTrue(tool.contains("export const ANCHORS_VERSION = '" + ReleaseAnchorFile.ANCHORS_VERSION + "';"));
        assertTrue(tool.contains(
                "export const ANCHORS_RELATIVE_PATH = '" + ReleaseAnchorFile.ANCHORS_RELATIVE_PATH + "';"));
        assertEquals(components(TrustAnchor.class), ReleaseAnchorFile.ANCHOR_FIELDS);
        assertEquals(
                quoted(tool, "export const ANCHORS_ROOT_FIELDS = Object.freeze([", "]);", "'"),
                ReleaseAnchorFile.ROOT_FIELDS);
        assertEquals(
                quoted(tool, "export const ANCHOR_FIELDS = Object.freeze([", "]);", "'"),
                ReleaseAnchorFile.ANCHOR_FIELDS);
        assertEquals(
                quoted(tool, "export const TRUST_LEVELS = Object.freeze([", "]);", "'"),
                ReleaseAnchorFile.TRUST_LEVELS);
        assertEquals(
                quoted(tool, "export const ANCHOR_STATUSES = Object.freeze([", "]);", "'"),
                ReleaseAnchorFile.ANCHOR_STATUSES);
        assertEquals(
                quoted(verifier, "PROHIBITED = List.of(", ");", "\""),
                quoted(anchorSource, "PROHIBITED = List.of(", ");", "\""));
        assertTrue(anchorSource.contains("refuse(\"TRUST_ANCHOR_INVALID\")"));
        assertTrue(anchorSource.contains("refuse(\"ROTATION_GAP\")"));
        assertEquals(components(OwnerApproval.class), ReleaseApprovalRecords.APPROVAL_FIELDS);
        assertTrue(ledgerSource.contains("LEDGER_VERSION = \"0.1.0\""));
        assertFalse(ReleaseVerificationGate.class.getPackageName().startsWith("com.authoritypro.platform."));
        for (String forbidden : List.of(
                "getenv", "System.getProperty", "@Component", "@Bean", "--force", "--report", "System.exit(0)")) {
            assertFalse(gate.contains(forbidden), "gate source must not contain " + forbidden);
        }
        assertNull(ReleaseVerificationGate.class.getResource("/release/trust-anchors.json"));
    }
}
