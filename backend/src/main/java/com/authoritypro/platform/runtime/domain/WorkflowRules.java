package com.authoritypro.platform.runtime.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import java.util.regex.Pattern;

public final class WorkflowRules {
    private static final Pattern TOKEN = Pattern.compile("^[a-z0-9][a-z0-9._-]{0,127}$");
    private static final Pattern STEP_TOKEN = Pattern.compile("^[a-z0-9][a-z0-9._-]{0,63}$");
    private static final Pattern ERROR_CODE = Pattern.compile("^[A-Z0-9_]{1,64}$");
    private static final Pattern DETAIL_CODE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:-]{0,127}$");

    private WorkflowRules() {}

    public static WorkflowRejectedException invalid() {
        return new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_INVALID);
    }

    public static WorkflowRejectedException invalid(Throwable cause) {
        return new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_INVALID, cause);
    }

    public static String requireToken(String value) {
        if (value == null || !TOKEN.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requireStepToken(String value) {
        if (value == null || !STEP_TOKEN.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requireDetailCodeNullable(String value) {
        if (value != null && (value.isEmpty() || !DETAIL_CODE.matcher(value).matches())) {
            throw invalid();
        }
        return value;
    }

    public static String requireErrorCode(String value) {
        if (value == null || !ERROR_CODE.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requireStoredErrorCode(String value) {
        if (value == null || !ERROR_CODE.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requirePayload(String payload, int maxBytes) {
        if (payload == null || payload.isEmpty() || maxBytes < 1 || maxBytes > 65536) {
            throw invalid();
        }
        int bytes = payload.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > maxBytes || payload.indexOf('\0') >= 0) {
            throw invalid();
        }
        return payload;
    }

    public static UUID requireUuid(UUID value) {
        if (value == null) {
            throw invalid();
        }
        return value;
    }

    public static Instant requireInstant(Instant value) {
        if (value == null) {
            throw invalid();
        }
        return value;
    }

    public static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("SHA-256 unavailable", failure);
        }
    }

    public static String canonicalDefinition(WorkflowDefinition definition) {
        StringBuilder builder = new StringBuilder();
        builder.append(definition.workflowKey()).append('|').append(definition.definitionVersion());
        for (WorkflowStepDefinition step : definition.steps()) {
            builder.append('|')
                    .append(step.stepOrder())
                    .append(':')
                    .append(step.stepKey())
                    .append(':')
                    .append(step.contract())
                    .append(':')
                    .append(step.contractVersion())
                    .append(':')
                    .append(step.mode())
                    .append(':')
                    .append(step.maxAttempts())
                    .append(':')
                    .append(step.timeoutSeconds())
                    .append(':')
                    .append(step.compensationContract() == null ? "" : step.compensationContract())
                    .append(':')
                    .append(step.compensationVersion() == null ? "" : step.compensationVersion());
        }
        return builder.toString();
    }

    public static String canonicalStart(
            String workflowKey, int definitionVersion, UUID correlationId, String inputPayload) {
        if (definitionVersion < 1) {
            throw invalid();
        }
        return requireToken(workflowKey)
                + '|'
                + definitionVersion
                + '|'
                + requireUuid(correlationId).toString()
                + '|'
                + sha256Hex(requirePayload(inputPayload, 65536));
    }

    public static String canonicalInstanceCommand(UUID instanceId, String detailCode) {
        return requireUuid(instanceId).toString()
                + '|'
                + (detailCode == null ? "" : requireDetailCodeNullable(detailCode));
    }
}
