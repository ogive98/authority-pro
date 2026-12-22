package com.authoritypro.release;

import com.authoritypro.platform.runtime.application.ProvenanceVerifier.OwnerApproval;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Release-side reader of the git-tracked owner approval records. One immutable record per approval
 * reference, handed to the Java verifier as caller-supplied facts; nothing is written, and a
 * withdrawal is a new reviewed commit that removes the record before the next release.
 */
public final class ReleaseApprovalRecords {
    public static final String APPROVALS_RELATIVE_PATH = "release/approvals";
    public static final List<String> APPROVAL_FIELDS =
            List.of("approvalRef", "packageId", "moduleVersion", "subjectDigest", "approvedAt");

    private static final int MAX_APPROVALS = 256;
    private static final int MAX_FILE = 16 * 1024;
    private static final Pattern REFERENCE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:/@-]*$");
    private static final Pattern CATALOGUE_ID = Pattern.compile(
            "^authority\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$");
    private static final Pattern VERSION = Pattern.compile("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)$");
    private static final Pattern DIGEST = Pattern.compile("^sha256:[0-9a-f]{64}$");
    private static final Pattern INSTANT = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z$");
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();

    private ReleaseApprovalRecords() {}

    public static List<OwnerApproval> load(Path directory) {
        if (!Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) return List.of();
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) refuse("APPROVALS_DIR_NOT_A_DIRECTORY");
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, "*.json")) {
            for (Path file : stream) files.add(file);
        } catch (IOException unreadable) {
            refuse("APPROVALS_DIR_UNREADABLE");
        }
        files.sort(Path::compareTo);
        if (files.size() > MAX_APPROVALS) refuse("SIZE_LIMIT_EXCEEDED");
        List<OwnerApproval> approvals = new ArrayList<>();
        Set<String> refs = new HashSet<>();
        for (Path file : files) {
            OwnerApproval approval = approval(parse(readBounded(file)));
            if (!refs.add(approval.approvalRef())) refuse("APPROVAL_DUPLICATE");
            approvals.add(approval);
        }
        return List.copyOf(approvals);
    }

    private static OwnerApproval approval(JsonNode root) {
        closed(root, APPROVAL_FIELDS);
        String approvalRef = textual(root.get("approvalRef"));
        String packageId = textual(root.get("packageId"));
        String moduleVersion = textual(root.get("moduleVersion"));
        String subjectDigest = textual(root.get("subjectDigest"));
        String approvedAt = textual(root.get("approvedAt"));
        if (!REFERENCE.matcher(approvalRef).matches()
                || !CATALOGUE_ID.matcher(packageId).matches()
                || !VERSION.matcher(moduleVersion).matches()
                || !DIGEST.matcher(subjectDigest).matches()
                || instant(approvedAt) == null) {
            refuse("APPROVAL_INVALID");
        }
        return new OwnerApproval(approvalRef, packageId, moduleVersion, subjectDigest, approvedAt);
    }

    private static byte[] readBounded(Path file) {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) refuse("APPROVAL_FILE_NOT_A_FILE");
        try {
            long size = Files.size(file);
            if (size <= 0 || size > MAX_FILE) refuse("APPROVAL_FILE_BOUNDS");
            return Files.readAllBytes(file);
        } catch (IOException unreadable) {
            refuse("APPROVAL_FILE_UNREADABLE");
            return new byte[0];
        }
    }

    private static JsonNode parse(byte[] bytes) {
        JsonNode root;
        try {
            root = MAPPER.readTree(bytes);
        } catch (RuntimeException invalid) {
            refuse("APPROVAL_INVALID_JSON");
            return null;
        }
        if (root == null || !root.isObject()) refuse("INVALID_RECORD");
        return root;
    }

    private static void closed(JsonNode object, List<String> fields) {
        if (object == null || !object.isObject()) refuse("INVALID_RECORD");
        for (Map.Entry<String, JsonNode> property : object.properties()) {
            if (!fields.contains(property.getKey())) refuse("UNKNOWN_FIELD");
        }
        for (String field : fields) {
            if (object.get(field) == null) refuse("MISSING_FIELD");
        }
    }

    private static String textual(JsonNode value) {
        if (value == null || !value.isTextual()) refuse("APPROVAL_INVALID");
        return value.asString();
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
        throw new ReleaseGateException(code);
    }
}
