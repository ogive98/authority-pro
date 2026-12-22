package com.authoritypro.release;

import com.authoritypro.platform.runtime.application.ProvenanceVerifier;
import com.authoritypro.platform.runtime.application.ProvenanceVerifier.ProvenanceStatement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Release-side reader of the git-tracked release ledger and its rollback check. The ledger records,
 * per package id, the highest module version and subject digest already released; a lower version,
 * or the same version with another subject digest, is refused with {@code PROVENANCE_ROLLBACK}.
 * Version ordering is used for this check only and never for dependency resolution.
 */
public final class ReleaseLedger {
    public static final String LEDGER_VERSION = "0.1.0";
    public static final String LEDGER_RELATIVE_PATH = "release/release-ledger.json";
    public static final List<String> ROOT_FIELDS = List.of("releaseLedgerVersion", "entries");
    public static final List<String> ENTRY_FIELDS = List.of("packageId", "moduleVersion", "subjectDigest");

    private static final int MAX_ENTRIES = 256;
    private static final int MAX_FILE = 64 * 1024;
    private static final Pattern CATALOGUE_ID = Pattern.compile(
            "^authority\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$");
    private static final Pattern VERSION = Pattern.compile("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)$");
    private static final Pattern DIGEST = Pattern.compile("^sha256:[0-9a-f]{64}$");
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();

    private ReleaseLedger() {}

    public static Ledger load(Path file) {
        JsonNode root = parse(readBounded(file));
        closed(root, ROOT_FIELDS, "LEDGER_INVALID");
        JsonNode version = root.get("releaseLedgerVersion");
        if (!version.isTextual()) refuse("LEDGER_INVALID");
        if (!LEDGER_VERSION.equals(version.asString())) refuse("LEDGER_VERSION_UNSUPPORTED");
        JsonNode array = root.get("entries");
        if (!array.isArray()) refuse("LEDGER_INVALID");
        if (array.size() > MAX_ENTRIES) refuse("SIZE_LIMIT_EXCEEDED");
        List<Entry> entries = new ArrayList<>();
        Set<String> packageIds = new HashSet<>();
        for (JsonNode item : array) {
            Entry entry = entry(item);
            if (!packageIds.add(entry.packageId())) refuse("LEDGER_INVALID");
            entries.add(entry);
        }
        return new Ledger(LEDGER_VERSION, List.copyOf(entries));
    }

    public static Set<String> rollbackCodes(Ledger ledger, ProvenanceStatement statement) {
        Set<String> codes = new TreeSet<>();
        if (ledger == null || statement == null) return codes;
        for (Entry entry : ledger.entries()) {
            if (!entry.packageId().equals(statement.packageId())) continue;
            int order = compare(statement.moduleVersion(), entry.moduleVersion());
            if (order < 0 || (order == 0 && !entry.subjectDigest().equals(statement.subjectDigest()))) {
                codes.add(ProvenanceVerifier.PROVENANCE_ROLLBACK);
            }
        }
        return codes;
    }

    private static int compare(String left, String right) {
        int[] a = numbers(left);
        int[] b = numbers(right);
        for (int index = 0; index < 3; index++) {
            int order = Integer.compare(a[index], b[index]);
            if (order != 0) return order;
        }
        return 0;
    }

    private static int[] numbers(String version) {
        Matcher matcher = VERSION.matcher(version == null ? "" : version);
        if (!matcher.matches()) return new int[] {-1, -1, -1};
        return new int[] {
            Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)), Integer.parseInt(matcher.group(3))
        };
    }

    private static Entry entry(JsonNode item) {
        closed(item, ENTRY_FIELDS, "LEDGER_INVALID");
        String packageId = textual(item.get("packageId"));
        String moduleVersion = textual(item.get("moduleVersion"));
        String subjectDigest = textual(item.get("subjectDigest"));
        if (!CATALOGUE_ID.matcher(packageId).matches()
                || !VERSION.matcher(moduleVersion).matches()
                || !DIGEST.matcher(subjectDigest).matches()) {
            refuse("LEDGER_INVALID");
        }
        return new Entry(packageId, moduleVersion, subjectDigest);
    }

    private static byte[] readBounded(Path file) {
        if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) refuse("LEDGER_MISSING");
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) refuse("LEDGER_NOT_A_FILE");
        try {
            long size = Files.size(file);
            if (size <= 0 || size > MAX_FILE) refuse("LEDGER_BOUNDS");
            return Files.readAllBytes(file);
        } catch (IOException unreadable) {
            refuse("LEDGER_MISSING");
            return new byte[0];
        }
    }

    private static JsonNode parse(byte[] bytes) {
        JsonNode root;
        try {
            root = MAPPER.readTree(bytes);
        } catch (RuntimeException invalid) {
            refuse("LEDGER_INVALID_JSON");
            return null;
        }
        if (root == null || !root.isObject()) refuse("LEDGER_INVALID");
        return root;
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

    private static String textual(JsonNode value) {
        if (value == null || !value.isTextual()) refuse("LEDGER_INVALID");
        return value.asString();
    }

    private static void refuse(String code) {
        throw new ReleaseGateException(code);
    }

    public record Entry(String packageId, String moduleVersion, String subjectDigest) {}

    public record Ledger(String releaseLedgerVersion, List<Entry> entries) {}
}
