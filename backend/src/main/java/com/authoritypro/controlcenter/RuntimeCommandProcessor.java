package com.authoritypro.controlcenter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Inert L28 (CC-ADR-038) runtime command and telemetry handler for authority-pro. It verifies
 * signed Control Center commands, executes the allowlist locally, keeps an idempotent ledger and
 * builds a closed telemetry payload. It is inert: wired only as a conditional bean with no caller
 * and never activated by a scheduler or gate here.
 */
public final class RuntimeCommandProcessor {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final Pattern UUID_PATTERN =
            Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    private static final Set<String> PURGE_CODES = Set.of(
            "CC.INSTALLATION_REVOKED", "CC.INSTALLATION_UNKNOWN", "CC.INSTANCE_INACTIVE", "CC.CUSTOMER_INACTIVE");
    private static final String LEDGER_FILE = "commands-ledger.json";
    public static final String DEFAULT_APP_VERSION = "0.1.0";

    private final RuntimeBootstrapClient client;
    private final String appVersion;
    private final String keyProtectionProvider;

    public RuntimeCommandProcessor(RuntimeBootstrapClient client, String appVersion, String keyProtectionProvider) {
        this.client = Objects.requireNonNull(client, "client");
        this.appVersion = appVersion == null || appVersion.isBlank() ? DEFAULT_APP_VERSION : appVersion;
        this.keyProtectionProvider = keyProtectionProvider == null ? "unknown" : keyProtectionProvider;
    }

    public record CommandVerification(boolean ok, String code, JsonNode payload) {
        static CommandVerification valid(JsonNode payload) {
            return new CommandVerification(true, null, payload);
        }

        static CommandVerification rejected(String code) {
            return new CommandVerification(false, code, null);
        }
    }

    public record TelemetrySnapshot(
            String health, boolean usable, boolean cachePresent, String rights, JsonNode payload) {}

    public record CommandResult(String status, String summary, Map<String, Object> data) {}

    public record CommandSkip(String commandId, String code) {}

    public record CommandOutcome(
            String commandId, String commandType, String status, boolean reported, boolean replayed, String code) {}

    public record ProcessResult(
            boolean ok,
            String reason,
            Integer status,
            boolean purged,
            String installationId,
            int pulled,
            int reported,
            List<CommandSkip> skipped,
            List<CommandOutcome> results) {
        static ProcessResult failure(String reason, Integer status, boolean purged) {
            return new ProcessResult(false, reason, status, purged, null, 0, 0, List.of(), List.of());
        }
    }

    public record TelemetryResult(
            boolean ok,
            String reason,
            Integer status,
            boolean purged,
            String installationId,
            String health,
            Boolean usable,
            Boolean cachePresent,
            String collectedAt) {
        static TelemetryResult failure(String reason, Integer status, boolean purged) {
            return new TelemetryResult(false, reason, status, purged, null, null, null, null, null);
        }
    }

    public Path ledgerPath() {
        return client.config().cachePath().resolveSibling(LEDGER_FILE);
    }

    public CommandVerification verifyDeliveredCommand(JsonNode delivered, List<TrustedKey> trustedKeys, Instant now) {
        JsonNode item = object(delivered);
        JsonNode envelope = item == null ? null : object(item.get("document"));
        if (envelope == null
                || !isIntegralOne(envelope.get("v"))
                || !isText(envelope.get("alg"), "ed25519")
                || text(envelope.get("keyId")) == null
                || text(envelope.get("signature")) == null
                || object(envelope.get("payload")) == null) {
            return CommandVerification.rejected("COMMAND_FORMAT_INVALID");
        }
        String keyId = text(envelope.get("keyId"));
        TrustedKey anchor = null;
        if (trustedKeys != null) {
            for (TrustedKey key : trustedKeys) {
                if (key != null && key.trustAnchor() && keyId.equals(key.keyId())) {
                    anchor = key;
                    break;
                }
            }
        }
        if (anchor == null) return CommandVerification.rejected("COMMAND_KEY_UNKNOWN");
        if (!ControlCenterCrypto.verifyEnvelope(envelope, anchor.publicKey())) {
            return CommandVerification.rejected("COMMAND_SIGNATURE_INVALID");
        }
        JsonNode payload = envelope.get("payload");
        String commandId = text(payload.get("commandId"));
        String idempotencyKey = text(payload.get("idempotencyKey"));
        JsonNode parameters = payload.get("parameters");
        if (commandId == null
                || !UUID_PATTERN.matcher(commandId).matches()
                || !commandId.equals(text(item.get("commandId")))
                || !isText(payload.get("agentId"), client.config().installationId())
                || !isText(
                        payload.get("targetInstanceId"),
                        client.config().expected().instanceId())
                || !isText(payload.get("commandType"), text(item.get("commandType")))
                || !isIntegralOne(payload.get("schemaVersion"))
                || idempotencyKey == null
                || idempotencyKey.isBlank()
                || (parameters != null && !parameters.isNull() && !parameters.isObject())) {
            return CommandVerification.rejected("COMMAND_BINDING_MISMATCH");
        }
        String commandType = text(payload.get("commandType"));
        if (!ControlCenterProtocol.COMMAND_TYPES.contains(commandType)) {
            return CommandVerification.rejected("COMMAND_UNKNOWN_TYPE");
        }
        Instant expiresAt = ControlCenterCrypto.instant(text(payload.get("expiresAt")));
        if (expiresAt == null) return CommandVerification.rejected("COMMAND_FORMAT_INVALID");
        if (now != null && !now.isBefore(expiresAt)) return CommandVerification.rejected("COMMAND_EXPIRED");
        return CommandVerification.valid(payload);
    }

    public TelemetrySnapshot collectTelemetry(Instant now) {
        OfflineEvaluation evaluation = client.evaluateOffline(now);
        boolean usable = evaluation instanceof OfflineEvaluation.Usable;
        String rights;
        if (evaluation instanceof OfflineEvaluation.Usable usableEvaluation) {
            rights = usableEvaluation.licenseState();
        } else if (evaluation instanceof OfflineEvaluation.Denied denied) {
            rights = denied.reason();
        } else {
            rights = "UNKNOWN";
        }
        if (rights == null || rights.isBlank()) rights = "UNKNOWN";
        boolean cachePresent = client.readCache().isPresent();
        String health = usable ? "OK" : "DEGRADED";
        ObjectNode payload = MAPPER.createObjectNode();
        payload.put("appVersion", truncate(appVersion, 64));
        payload.put("health", health);
        payload.put("collectedAt", now.toString());
        ArrayNode components = payload.putArray("components");
        ObjectNode runtime = components.addObject();
        runtime.put("name", "runtime");
        runtime.put("status", usable ? "UP" : "DEGRADED");
        ObjectNode metrics = payload.putObject("metrics");
        metrics.put("cache_present", cachePresent ? 1 : 0);
        metrics.put("rights_usable", usable ? 1 : 0);
        return new TelemetrySnapshot(health, usable, cachePresent, rights, payload);
    }

    public CommandResult executeCommand(JsonNode payload, Instant now) {
        String commandType = text(payload.get("commandType"));
        JsonNode parameters = object(payload.get("parameters"));
        if ("HEALTH_CHECK".equals(commandType)) {
            TelemetrySnapshot snapshot = collectTelemetry(now);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("cache_present", snapshot.cachePresent());
            data.put("usable", snapshot.usable());
            data.put("rights", truncate(snapshot.rights(), 200));
            data.put("key_protection", truncate(keyProtectionProvider, 64));
            String summary =
                    snapshot.usable() ? "Runtime healthy" : truncate("Runtime degraded: " + snapshot.rights(), 500);
            return new CommandResult("SUCCEEDED", summary, data);
        }
        if ("SYNC_NOW".equals(commandType)) {
            String rawScope = parameters == null ? null : text(parameters.get("scope"));
            String scope = rawScope == null ? "ALL" : rawScope;
            if (!ControlCenterProtocol.SYNC_SCOPES.contains(scope)) {
                return new CommandResult("FAILED", truncate("Unsupported sync scope: " + scope, 500), null);
            }
            RefreshResult refreshed = client.refresh();
            if (!refreshed.ok()) {
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("scope", truncate(scope, 64));
                return new CommandResult("FAILED", truncate("Sync refused: " + refreshed.reason(), 500), data);
            }
            Instant evaluationNow = now != null ? now : client.config().clock().get();
            OfflineEvaluation evaluation = client.evaluateOffline(evaluationNow);
            boolean usable = evaluation instanceof OfflineEvaluation.Usable;
            BootstrapVerifier.Verified verified = refreshed.verified();
            String license = verified != null && verified.licenseState() != null ? verified.licenseState() : "NONE";
            String entitlement =
                    verified != null && verified.entitlementState() != null ? verified.entitlementState() : "NONE";
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("scope", truncate(scope, 64));
            data.put("license", truncate(license, 32));
            data.put("entitlement", truncate(entitlement, 32));
            data.put("usable", usable);
            return new CommandResult("SUCCEEDED", truncate("Sync completed (scope=" + scope + ")", 500), data);
        }
        if ("COLLECT_TELEMETRY".equals(commandType)) {
            TelemetrySnapshot snapshot = collectTelemetry(now);
            boolean sent = false;
            try {
                RuntimeBootstrapClient.SignedResponse posted = client.signedPost(
                        ControlCenterProtocol.TELEMETRY_PATH, snapshot.payload().toString());
                sent = posted.status() == 200;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } catch (IOException | RuntimeException ignored) {
                // Telemetry stays best effort for the command result.
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("health", snapshot.health());
            data.put("sent", sent);
            data.put("cache_present", snapshot.cachePresent());
            return new CommandResult(
                    sent ? "SUCCEEDED" : "FAILED", sent ? "Telemetry collected" : "Telemetry refused", data);
        }
        return new CommandResult("FAILED", "Unsupported command type", null);
    }

    public ProcessResult processCommands() {
        RuntimeBootstrapClient.SignedResponse response;
        try {
            response = client.signedGet(ControlCenterProtocol.COMMANDS_PATH);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return ProcessResult.failure("NETWORK_ERROR", null, false);
        } catch (IOException | RuntimeException networkFailure) {
            return ProcessResult.failure("NETWORK_ERROR", null, false);
        }
        if (response.status() != 200) {
            return handleRejectedProcess(response);
        }
        JsonNode commandsNode = response.body().isObject() ? response.body().get("commands") : null;
        List<JsonNode> delivered = new ArrayList<>();
        if (commandsNode != null && commandsNode.isArray()) {
            for (JsonNode item : commandsNode) delivered.add(item);
        }
        List<TrustedKey> trustedKeys = client.fetchKeyHistory();
        if (trustedKeys == null) {
            return ProcessResult.failure("KEY_HISTORY_UNAVAILABLE", null, false);
        }
        Path ledgerPath = ledgerPath();
        CommandLedger.Ledger ledger = new CommandLedger.Ledger(new LinkedHashMap<>());
        if (Files.exists(ledgerPath)) {
            Optional<CommandLedger.Ledger> read = CommandLedger.read(ledgerPath);
            if (read.isEmpty()) return ProcessResult.failure("LEDGER_INVALID", null, false);
            ledger = read.get();
        }
        List<CommandSkip> skipped = new ArrayList<>();
        List<CommandOutcome> results = new ArrayList<>();
        int reported = 0;
        for (JsonNode deliveredItem : delivered) {
            JsonNode item = object(deliveredItem);
            String rawId = text(item == null ? null : item.get("commandId"));
            String deliveredId = rawId == null ? "unknown" : rawId;
            Instant verificationNow = client.config().clock().get();
            CommandVerification verification = verifyDeliveredCommand(deliveredItem, trustedKeys, verificationNow);
            if (!verification.ok()) {
                skipped.add(new CommandSkip(deliveredId, verification.code()));
                continue;
            }
            JsonNode payload = verification.payload();
            String commandId = text(payload.get("commandId"));
            String commandType = text(payload.get("commandType"));
            String idempotencyKey = text(payload.get("idempotencyKey"));
            CommandLedger.Entry entry = ledger.entry(commandId);
            if (entry != null && !Objects.equals(entry.idempotencyKey(), idempotencyKey)) {
                skipped.add(new CommandSkip(commandId, "COMMAND_IDEMPOTENCY_MISMATCH"));
                continue;
            }
            if (entry != null && entry.reportedAt() != null) {
                skipped.add(new CommandSkip(commandId, "COMMAND_ALREADY_REPORTED"));
                continue;
            }
            Instant executedAt = client.config().clock().get();
            if (entry == null) {
                CommandResult result;
                try {
                    result = executeCommand(payload, executedAt);
                } catch (RuntimeException executionFailure) {
                    String message = executionFailure.getMessage() == null
                            ? executionFailure.getClass().getSimpleName()
                            : executionFailure.getMessage();
                    result = new CommandResult("FAILED", truncate("Execution error: " + message, 500), null);
                }
                entry = new CommandLedger.Entry(
                        idempotencyKey, executedAt.toString(), resultJson(result), null, "PENDING");
                ledger = ledger.withEntry(commandId, entry);
                try {
                    CommandLedger.writeAtomic(ledgerPath, ledger);
                } catch (IOException writeFailure) {
                    return ProcessResult.failure("LEDGER_WRITE_FAILED", null, false);
                }
            }
            RuntimeBootstrapClient.SignedResponse submitted;
            try {
                submitted = client.signedPost(
                        ControlCenterProtocol.COMMANDS_PATH + "/" + commandId + "/result",
                        entry.result().toString());
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                results.add(new CommandOutcome(
                        commandId, commandType, resultStatus(entry), false, false, "RESULT_NOT_REPORTED"));
                continue;
            } catch (IOException | RuntimeException postFailure) {
                results.add(new CommandOutcome(
                        commandId, commandType, resultStatus(entry), false, false, "RESULT_NOT_REPORTED"));
                continue;
            }
            String nowIso = client.config().clock().get().toString();
            if (submitted.status() == 200) {
                JsonNode replayedNode =
                        submitted.body().isObject() ? submitted.body().get("replayed") : null;
                boolean replayed = replayedNode != null && replayedNode.isBoolean() && replayedNode.asBoolean();
                entry = new CommandLedger.Entry(
                        entry.idempotencyKey(),
                        entry.executedAt(),
                        entry.result(),
                        nowIso,
                        replayed ? "REPLAYED" : "REPORTED");
                reported++;
                results.add(new CommandOutcome(commandId, commandType, resultStatus(entry), true, replayed, null));
            } else {
                JsonNode codeNode =
                        submitted.body().isObject() ? submitted.body().get("code") : null;
                String code =
                        codeNode != null && codeNode.isString() ? codeNode.asString() : "HTTP_" + submitted.status();
                if (submitted.status() == 409 && ControlCenterProtocol.TERMINAL_RESULT_CODES.contains(code)) {
                    entry = new CommandLedger.Entry(
                            entry.idempotencyKey(), entry.executedAt(), entry.result(), nowIso, code);
                } else {
                    entry = new CommandLedger.Entry(
                            entry.idempotencyKey(),
                            entry.executedAt(),
                            entry.result(),
                            entry.reportedAt(),
                            "RESULT_REJECTED");
                }
                results.add(new CommandOutcome(commandId, commandType, resultStatus(entry), false, false, code));
            }
            ledger = ledger.withEntry(commandId, entry);
            try {
                CommandLedger.writeAtomic(ledgerPath, ledger);
            } catch (IOException writeFailure) {
                return ProcessResult.failure("LEDGER_WRITE_FAILED", null, false);
            }
        }
        try {
            CommandLedger.writeAtomic(ledgerPath, ledger);
        } catch (IOException writeFailure) {
            return ProcessResult.failure("LEDGER_WRITE_FAILED", null, false);
        }
        return new ProcessResult(
                true,
                null,
                null,
                false,
                client.config().installationId(),
                delivered.size(),
                reported,
                skipped,
                results);
    }

    public TelemetryResult sendTelemetry() {
        Instant now = client.config().clock().get();
        TelemetrySnapshot snapshot = collectTelemetry(now);
        RuntimeBootstrapClient.SignedResponse response;
        try {
            response = client.signedPost(
                    ControlCenterProtocol.TELEMETRY_PATH, snapshot.payload().toString());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return TelemetryResult.failure("NETWORK_ERROR", null, false);
        } catch (IOException | RuntimeException networkFailure) {
            return TelemetryResult.failure("NETWORK_ERROR", null, false);
        }
        if (response.status() != 200) {
            TelemetryResult rejected = handleRejectedTelemetry(response);
            return rejected;
        }
        return new TelemetryResult(
                true,
                null,
                null,
                false,
                client.config().installationId(),
                snapshot.health(),
                snapshot.usable(),
                snapshot.cachePresent(),
                now.toString());
    }

    private ProcessResult handleRejectedProcess(RuntimeBootstrapClient.SignedResponse response) {
        if (response.status() == 403) {
            JsonNode codeNode = response.body().isObject() ? response.body().get("code") : null;
            String code = codeNode != null && codeNode.isString() ? codeNode.asString() : "FORBIDDEN";
            boolean purged = PURGE_CODES.contains(code);
            if (purged) {
                try {
                    client.purgeCache();
                } catch (RuntimeException ignored) {
                    // The purge reason remains the reported outcome.
                }
            }
            return ProcessResult.failure(code, 403, purged);
        }
        return ProcessResult.failure("HTTP_" + response.status(), response.status(), false);
    }

    private TelemetryResult handleRejectedTelemetry(RuntimeBootstrapClient.SignedResponse response) {
        if (response.status() == 403) {
            JsonNode codeNode = response.body().isObject() ? response.body().get("code") : null;
            String code = codeNode != null && codeNode.isString() ? codeNode.asString() : "FORBIDDEN";
            boolean purged = PURGE_CODES.contains(code);
            if (purged) {
                try {
                    client.purgeCache();
                } catch (RuntimeException ignored) {
                    // The purge reason remains the reported outcome.
                }
            }
            return TelemetryResult.failure(code, 403, purged);
        }
        return TelemetryResult.failure("HTTP_" + response.status(), response.status(), false);
    }

    private static ObjectNode resultJson(CommandResult result) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("status", result.status() == null ? "FAILED" : result.status());
        node.put("summary", truncate(result.summary() == null ? "" : result.summary(), 500));
        if (result.data() != null) {
            ObjectNode data = node.putObject("data");
            result.data().forEach((key, value) -> {
                if (value instanceof Boolean bool) data.put(key, bool);
                else if (value instanceof Integer integer) data.put(key, integer);
                else if (value instanceof Long longValue) data.put(key, longValue);
                else if (value instanceof Number number) data.put(key, number.doubleValue());
                else if (value != null) data.put(key, truncate(value.toString(), 200));
            });
        }
        return node;
    }

    private static String resultStatus(CommandLedger.Entry entry) {
        String status = text(entry.result().get("status"));
        return status == null ? "FAILED" : status;
    }

    private static JsonNode object(JsonNode node) {
        return node != null && node.isObject() ? node : null;
    }

    private static String text(JsonNode node) {
        return node != null && node.isString() ? node.asString() : null;
    }

    private static boolean isText(JsonNode node, String expected) {
        return node != null
                && node.isString()
                && expected != null
                && node.asString().equals(expected);
    }

    private static boolean isIntegralOne(JsonNode node) {
        return node != null && node.isIntegralNumber() && node.asInt() == 1;
    }

    private static String truncate(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }
}
