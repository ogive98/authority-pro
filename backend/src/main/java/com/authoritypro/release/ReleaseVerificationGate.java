package com.authoritypro.release;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.DetachedSignature;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.OwnerApproval;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.ProvenanceResult;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.ProvenanceStatement;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.TrustAnchor;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.VerificationInput;
import com.authoritypro.platform.runtime.application.TechnicalPackageValidator.PackageFacts;
import com.authoritypro.platform.runtime.infrastructure.manifest.ClasspathModuleCatalogueLoader;
import com.authoritypro.platform.runtime.infrastructure.registry.ClasspathCapabilityRegistryLoader;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Owner-run release verification gate (Level C P1/P4/P5/P6). It observes the digest of the built
 * artefact from its bytes, reads the platform anchor file, the git-tracked owner approval records
 * and the release ledger, hands caller-supplied facts to the single Java {@link ProvenanceVerifier}
 * and admits the artefact only when the outcome is {@code VERIFIED} and no rollback code applies.
 * Enforcement lives here, outside the application runtime path: no bean, no startup scan, no
 * property, environment variable or bypass, and no report-only mode. It is read-only and launches
 * with the built artefact on its classpath, so the compiled manifests it validates are the ones of
 * the artefact under admission.
 */
public final class ReleaseVerificationGate {
    public static final String GATE_VERSION = "0.1.0";
    public static final String ADMITTED = "RELEASE_ADMITTED";
    public static final String REFUSED = "RELEASE_REFUSED";
    public static final List<String> REQUEST_FIELDS =
            List.of("requestVersion", "packageFacts", "artefactFile", "statementFile", "signatureFile", "evaluatedAt");
    public static final List<String> FACT_FIELDS = List.of(
            "packageId",
            "moduleVersion",
            "manifestRef",
            "catalogueRecordRefs",
            "dependencyRefs",
            "compatibilityTupleRefs",
            "uiContributionRefs",
            "provenanceRef");
    public static final List<String> STATEMENT_FIELDS = List.of(
            "statementVersion",
            "statementRef",
            "packageId",
            "moduleVersion",
            "trustLevel",
            "subjectDigest",
            "artefactDigest",
            "releaseEvidenceRef",
            "ownerApprovalRef",
            "keyId",
            "issuedAt");
    public static final List<String> SIGNATURE_FIELDS = List.of("algorithm", "value");

    private static final int MAX_PATH = 1024;
    private static final int MAX_REQUEST = 64 * 1024;
    private static final int MAX_STATEMENT = 64 * 1024;
    private static final int MAX_SIGNATURE = 4 * 1024;
    private static final long MAX_ARTEFACT = 512L * 1024 * 1024;
    private static final Pattern INSTANT = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z$");
    private static final Pattern BOUNDED_CODE = Pattern.compile("^[A-Z][A-Z0-9_]{2,}$");
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();

    private ReleaseVerificationGate() {}

    public static void main(String[] args) {
        System.exit(execute(args, System.out, System.err));
    }

    public static int execute(String[] args, PrintStream out, PrintStream err) {
        try {
            Map<String, String> parsed = arguments(args);
            Path repository = directory(parsed.get("--repository"), "REPOSITORY");
            Path request = file(parsed.get("--request"), "REQUEST_FILE", MAX_REQUEST);
            GateResult result = run(repository, request);
            if (result.admitted()) {
                out.println(result.output());
                return 0;
            }
            err.println(result.output());
            return 2;
        } catch (ReleaseGateException refusal) {
            err.println(REFUSED + " " + refusal.code());
            return 2;
        } catch (RuntimeException unexpected) {
            err.println(REFUSED + " INTERNAL_ERROR");
            return 2;
        }
    }

    public static GateResult run(Path repositoryRoot, Path requestFile) {
        Request request = request(file(requestFile.toString(), "REQUEST_FILE", MAX_REQUEST));
        String artefactDigest = digestOf(request.artefactFile());
        ProvenanceStatement statement = statement(request.statementFile());
        DetachedSignature signature = signature(request.signatureFile());
        List<TrustAnchor> anchors =
                ReleaseAnchorFile.load(repositoryRoot.resolve(ReleaseAnchorFile.ANCHORS_RELATIVE_PATH));
        List<OwnerApproval> approvals =
                ReleaseApprovalRecords.load(repositoryRoot.resolve(ReleaseApprovalRecords.APPROVALS_RELATIVE_PATH));
        ReleaseLedger.Ledger ledger = ReleaseLedger.load(repositoryRoot.resolve(ReleaseLedger.LEDGER_RELATIVE_PATH));
        Set<String> codes = new TreeSet<>(ReleaseLedger.rollbackCodes(ledger, statement));
        ModuleCatalogue modules = new ClasspathModuleCatalogueLoader().load();
        CapabilityRegistry registry =
                modules.available() ? new ClasspathCapabilityRegistryLoader().load(modules) : null;
        ProvenanceResult result = new ProvenanceVerifier()
                .verify(new VerificationInput(
                        request.facts(),
                        registry,
                        modules,
                        List.of(),
                        statement,
                        signature,
                        anchors,
                        approvals,
                        artefactDigest,
                        request.evaluatedAt()));
        codes.addAll(result.codes());
        boolean admitted = codes.isEmpty() && result.verified();
        return new GateResult(
                admitted, result.packageId(), result.trustLevel(), result.keyId(), artefactDigest, List.copyOf(codes));
    }

    private static Map<String, String> arguments(String[] args) {
        if (args == null || args.length != 4) refuse("ARGUMENTS_INVALID");
        Map<String, String> parsed = new HashMap<>();
        for (int index = 0; index < args.length; index += 2) {
            String flag = args[index];
            String value = args[index + 1];
            if (!List.of("--repository", "--request").contains(flag)
                    || value == null
                    || value.isEmpty()
                    || parsed.put(flag, value) != null) {
                refuse("ARGUMENTS_INVALID");
            }
        }
        if (!parsed.containsKey("--repository") || !parsed.containsKey("--request")) refuse("ARGUMENTS_INVALID");
        return parsed;
    }

    private static Request request(JsonNode root) {
        closed(root, REQUEST_FIELDS, "GATE_REQUEST_INVALID");
        JsonNode version = root.get("requestVersion");
        if (!version.isTextual()) refuse("GATE_REQUEST_INVALID");
        if (!GATE_VERSION.equals(version.asString())) refuse("GATE_VERSION_UNSUPPORTED");
        PackageFacts facts = facts(root.get("packageFacts"));
        Path artefact = file(text(root.get("artefactFile")), "ARTEFACT_FILE", MAX_ARTEFACT);
        Path statementFile = file(text(root.get("statementFile")), "STATEMENT_FILE", MAX_STATEMENT);
        Path signatureFile = file(text(root.get("signatureFile")), "SIGNATURE_FILE", MAX_SIGNATURE);
        String evaluatedAt = text(root.get("evaluatedAt"));
        if (instant(evaluatedAt) == null) refuse("GATE_REQUEST_INVALID");
        return new Request(facts, artefact, statementFile, signatureFile, Instant.parse(evaluatedAt));
    }

    private static Request request(Path path) {
        JsonNode root;
        try {
            root = MAPPER.readTree(Files.readAllBytes(path));
        } catch (IOException | RuntimeException invalid) {
            refuse("GATE_REQUEST_INVALID");
            return null;
        }
        if (root == null || !root.isObject()) refuse("GATE_REQUEST_INVALID");
        return request(root);
    }

    private static PackageFacts facts(JsonNode node) {
        closed(node, FACT_FIELDS, "GATE_REQUEST_INVALID");
        return new PackageFacts(
                text(node.get("packageId")),
                text(node.get("moduleVersion")),
                text(node.get("manifestRef")),
                texts(node.get("catalogueRecordRefs")),
                texts(node.get("dependencyRefs")),
                texts(node.get("compatibilityTupleRefs")),
                texts(node.get("uiContributionRefs")),
                text(node.get("provenanceRef")),
                null,
                null);
    }

    private static ProvenanceStatement statement(Path file) {
        JsonNode root = parse(file, "STATEMENT_INVALID_JSON");
        closed(root, STATEMENT_FIELDS, "STATEMENT_INVALID");
        JsonNode approval = root.get("ownerApprovalRef");
        String ownerApprovalRef = approval.isNull() ? null : text(approval, "STATEMENT_INVALID");
        return new ProvenanceStatement(
                text(root.get("statementVersion"), "STATEMENT_INVALID"),
                text(root.get("statementRef"), "STATEMENT_INVALID"),
                text(root.get("packageId"), "STATEMENT_INVALID"),
                text(root.get("moduleVersion"), "STATEMENT_INVALID"),
                text(root.get("trustLevel"), "STATEMENT_INVALID"),
                text(root.get("subjectDigest"), "STATEMENT_INVALID"),
                text(root.get("artefactDigest"), "STATEMENT_INVALID"),
                text(root.get("releaseEvidenceRef"), "STATEMENT_INVALID"),
                ownerApprovalRef,
                text(root.get("keyId"), "STATEMENT_INVALID"),
                text(root.get("issuedAt"), "STATEMENT_INVALID"));
    }

    private static DetachedSignature signature(Path file) {
        JsonNode root = parse(file, "SIGNATURE_INVALID_JSON");
        closed(root, SIGNATURE_FIELDS, "SIGNATURE_INVALID");
        return new DetachedSignature(
                text(root.get("algorithm"), "SIGNATURE_INVALID"), text(root.get("value"), "SIGNATURE_INVALID"));
    }

    private static JsonNode parse(Path file, String invalidJson) {
        JsonNode root;
        try {
            root = MAPPER.readTree(Files.readAllBytes(file));
        } catch (IOException | RuntimeException invalid) {
            refuse(invalidJson);
            return null;
        }
        if (root == null || !root.isObject()) refuse(invalidJson);
        return root;
    }

    private static String digestOf(Path artefact) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", unavailable);
        }
        long total = 0;
        try (InputStream input = Files.newInputStream(artefact, LinkOption.NOFOLLOW_LINKS)) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_ARTEFACT) refuse("ARTEFACT_FILE_BOUNDS");
                digest.update(buffer, 0, read);
            }
        } catch (IOException unreadable) {
            refuse("ARTEFACT_FILE_MISSING");
        }
        if (total == 0) refuse("ARTEFACT_FILE_BOUNDS");
        return "sha256:" + HexFormat.of().formatHex(digest.digest());
    }

    private static Path file(String value, String prefix, long max) {
        if (value == null || value.isEmpty()) refuse(prefix + "_REQUIRED");
        if (value.length() > MAX_PATH
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0
                || value.indexOf(0) >= 0) {
            refuse(prefix + "_NOT_ABSOLUTE");
        }
        Path path;
        try {
            path = Path.of(value);
        } catch (RuntimeException invalid) {
            refuse(prefix + "_NOT_ABSOLUTE");
            return null;
        }
        if (!path.isAbsolute()) refuse(prefix + "_NOT_ABSOLUTE");
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) refuse(prefix + "_MISSING");
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) refuse(prefix + "_NOT_A_FILE");
        try {
            long size = Files.size(path);
            if (size <= 0 || size > max) refuse(prefix + "_BOUNDS");
        } catch (IOException unreadable) {
            refuse(prefix + "_MISSING");
        }
        return path;
    }

    private static Path directory(String value, String prefix) {
        if (value == null || value.isEmpty()) refuse(prefix + "_REQUIRED");
        if (value.length() > MAX_PATH
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0
                || value.indexOf(0) >= 0) {
            refuse(prefix + "_NOT_ABSOLUTE");
        }
        Path path;
        try {
            path = Path.of(value);
        } catch (RuntimeException invalid) {
            refuse(prefix + "_NOT_ABSOLUTE");
            return null;
        }
        if (!path.isAbsolute()) refuse(prefix + "_NOT_ABSOLUTE");
        if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) refuse(prefix + "_NOT_A_DIRECTORY");
        return path;
    }

    private static void closed(JsonNode object, List<String> fields, String code) {
        if (object == null || !object.isObject()) refuse(code);
        for (Map.Entry<String, JsonNode> property : object.properties()) {
            if (!fields.contains(property.getKey())) refuse("UNKNOWN_FIELD");
        }
        for (String field : fields) {
            if (object.get(field) == null) refuse("MISSING_FIELD");
        }
    }

    private static String text(JsonNode value) {
        return text(value, "GATE_REQUEST_INVALID");
    }

    private static String text(JsonNode value, String code) {
        if (value == null || !value.isTextual() || value.asString().isEmpty()) refuse(code);
        return value.asString();
    }

    private static List<String> texts(JsonNode value) {
        if (value == null || !value.isArray()) refuse("GATE_REQUEST_INVALID");
        List<String> items = new ArrayList<>();
        for (JsonNode item : value) {
            if (!item.isTextual()) refuse("GATE_REQUEST_INVALID");
            items.add(item.asString());
        }
        return items;
    }

    private static Instant instant(String value) {
        if (value == null || !INSTANT.matcher(value).matches()) return null;
        try {
            Instant parsed = Instant.parse(value);
            return parsed.toString().equals(value) ? parsed : null;
        } catch (DateTimeParseException invalid) {
            return null;
        }
    }

    private static void refuse(String code) {
        throw new ReleaseGateException(BOUNDED_CODE.matcher(code).matches() ? code : "INTERNAL_ERROR");
    }

    /** Caller-supplied admission request read from one closed JSON record. */
    public record Request(
            PackageFacts facts, Path artefactFile, Path statementFile, Path signatureFile, Instant evaluatedAt) {}

    /** Admission outcome with bounded, sorted codes; an admitted result has no code. */
    public record GateResult(
            boolean admitted,
            String packageId,
            String trustLevel,
            String keyId,
            String artefactDigest,
            List<String> codes) {
        public GateResult {
            codes = List.copyOf(codes);
        }

        public String output() {
            if (admitted) {
                return ADMITTED + " packageId=" + packageId + " trustLevel=" + trustLevel + " keyId=" + keyId
                        + " artefactDigest=" + artefactDigest;
            }
            return REFUSED + " codes=" + String.join(",", codes);
        }
    }
}
