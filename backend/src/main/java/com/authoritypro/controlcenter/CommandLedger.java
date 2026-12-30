package com.authoritypro.controlcenter;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Atomic local ledger of consumed Control Center commands (L28 / CC-ADR-038). It stores bounded
 * results and idempotency outcomes only, never an enrollment token, signature or private key.
 */
public final class CommandLedger {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private CommandLedger() {}

    public record Entry(String idempotencyKey, String executedAt, JsonNode result, String reportedAt, String outcome) {}

    public record Ledger(Map<String, Entry> entries) {
        public Ledger {
            entries = entries == null ? new LinkedHashMap<>() : new LinkedHashMap<>(entries);
        }

        public Entry entry(String commandId) {
            return entries.get(commandId);
        }

        public Ledger withEntry(String commandId, Entry entry) {
            Map<String, Entry> next = new LinkedHashMap<>(entries);
            next.put(commandId, entry);
            return new Ledger(next);
        }
    }

    public static Optional<Ledger> read(Path ledgerPath) {
        try {
            JsonNode root = MAPPER.readTree(Files.readAllBytes(ledgerPath));
            if (root == null || !root.isObject()) return Optional.empty();
            JsonNode version = root.get("v");
            JsonNode entriesNode = root.get("entries");
            if (version == null
                    || !version.isIntegralNumber()
                    || version.asInt() != ControlCenterProtocol.LEDGER_VERSION
                    || entriesNode == null
                    || !entriesNode.isObject()) {
                return Optional.empty();
            }
            Map<String, Entry> entries = new LinkedHashMap<>();
            for (Map.Entry<String, JsonNode> property : entriesNode.properties()) {
                Entry entry = parseEntry(property.getValue());
                if (entry == null) return Optional.empty();
                entries.put(property.getKey(), entry);
            }
            return Optional.of(new Ledger(entries));
        } catch (IOException | RuntimeException absentOrInvalid) {
            return Optional.empty();
        }
    }

    private static Entry parseEntry(JsonNode node) {
        if (node == null || !node.isObject()) return null;
        String idempotencyKey = text(node.get("idempotencyKey"));
        String executedAt = text(node.get("executedAt"));
        JsonNode result = node.get("result");
        JsonNode reportedAtNode = node.get("reportedAt");
        String outcome = text(node.get("outcome"));
        if (idempotencyKey == null
                || executedAt == null
                || result == null
                || !result.isObject()
                || outcome == null
                || (reportedAtNode != null && !reportedAtNode.isNull() && !reportedAtNode.isString())) {
            return null;
        }
        String reportedAt = reportedAtNode != null && reportedAtNode.isString() ? reportedAtNode.asString() : null;
        return new Entry(idempotencyKey, executedAt, result, reportedAt, outcome);
    }

    public static void writeAtomic(Path ledgerPath, Ledger ledger) throws IOException {
        Path parent = ledgerPath.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        Path temporary = ledgerPath.resolveSibling(
                ledgerPath.getFileName() + "." + UUID.randomUUID().toString().replace("-", "") + ".tmp");
        byte[] bytes = MAPPER.writeValueAsBytes(serialize(ledger));
        try {
            Files.write(temporary, bytes);
            try {
                Files.move(temporary, ledgerPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException fallback) {
                Files.move(temporary, ledgerPath, StandardCopyOption.REPLACE_EXISTING);
            }
            restrictPermissions(ledgerPath);
        } catch (IOException | RuntimeException failure) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ignored) {
                // The original failure is more useful than a cleanup failure.
            }
            if (failure instanceof IOException io) throw io;
            throw failure;
        }
    }

    private static void restrictPermissions(Path ledgerPath) {
        try {
            Files.setPosixFilePermissions(ledgerPath, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException | IOException ignored) {
            // Best effort on non-POSIX filesystems (Windows).
        }
    }

    private static ObjectNode serialize(Ledger ledger) {
        ObjectNode root = MAPPER.createObjectNode();
        root.put("v", ControlCenterProtocol.LEDGER_VERSION);
        ObjectNode entries = root.putObject("entries");
        for (Map.Entry<String, Entry> property : ledger.entries().entrySet()) {
            Entry entry = property.getValue();
            ObjectNode node = entries.putObject(property.getKey());
            node.put("idempotencyKey", entry.idempotencyKey());
            node.put("executedAt", entry.executedAt());
            node.set("result", entry.result());
            if (entry.reportedAt() == null) node.putNull("reportedAt");
            else node.put("reportedAt", entry.reportedAt());
            node.put("outcome", entry.outcome());
        }
        return root;
    }

    private static String text(JsonNode node) {
        return node != null && node.isString() ? node.asString() : null;
    }
}
