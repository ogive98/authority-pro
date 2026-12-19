package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.application.CatalogueRecordException.Code;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/**
 * Fail-closed runtime validator of the open catalogue record dialect {@code
 * authority-catalogue-record} {@code 0.1.0}. It mirrors the reference semantics: closed envelope
 * and block grammar, exact identifier and three-part version rules, evidence and lifecycle
 * agreement, mutation declaration rules and prohibited-content scan. Rejection is fail-fast with a
 * bounded code; descriptor content is never echoed, and validation never registers or grants
 * anything.
 */
public final class CatalogueRecordValidator {
    public static final String DIALECT_VERSION = "0.1.0";
    public static final int MAX_RECORD_BYTES = 64 * 1024;
    public static final int MAX_TEXT = 2000;
    public static final int SEGMENT_BUDGET = 115;
    // "authority." + four segments + three dots + the budget; checked before the regex runs.
    public static final int MAX_CATALOGUE_ID_LENGTH = "authority.".length() + SEGMENT_BUDGET + 3;
    public static final String UNKNOWN = "UNKNOWN — REQUIRES VERIFICATION";

    public static final List<String> COMPONENT_TYPES = List.of(
            "Platform Foundation",
            "Platform Engine",
            "Business Module",
            "Submodule",
            "Capability",
            "Functionality",
            "Builder",
            "Studio",
            "Application",
            "Portal",
            "Connector",
            "Extension",
            "Workflow",
            "Agent",
            "Template",
            "Industry Pack",
            "Country Pack",
            "Data Entity",
            "Event",
            "Command",
            "Query",
            "Policy",
            "Resource");
    public static final List<String> FAMILIES =
            List.of("F01", "F02", "F03", "F04", "F05", "F06", "F07", "F08", "F09", "F10", "F11", "F12");
    public static final List<String> STATUSES = List.of("EXISTANT", "DOCUMENTÉ", "À CONCEVOIR", "FUTUR");
    public static final List<String> LIFECYCLE_STATES = List.of(
            "Draft", "Validated", "Approved", "Available", "Enabled", "Disabled", "Deprecated", "Retired", "Archived");
    public static final List<String> EXTENSION_BLOCKS = List.of(
            "taxonomy",
            "functional",
            "input",
            "output",
            "connectivity",
            "automation",
            "ai",
            "security",
            "dependency",
            "ui",
            "lifecycle",
            "commercial",
            "operational");

    private static final List<String> CAPABILITY_KINDS =
            List.of("read", "mutation", "event", "trigger", "condition", "transformation", "ai-tool");
    private static final List<String> SENSITIVITY = List.of("public", "internal", "confidential", "restricted");
    private static final List<String> TENANT_CONTEXT = List.of("required", "control-plane-only");
    private static final List<String> AUDIT_REQUIREMENT = List.of("none", "standard", "elevated");
    private static final List<String> TRUST_LEVEL = List.of("first-party", "partner", "untrusted");
    private static final List<String> IDEMPOTENCY =
            List.of("not-applicable", "idempotent-key", "at-most-once", "at-least-once");
    private static final List<String> EXPOSURE_CLASS =
            List.of("none", "read-only", "suggest", "act-with-approval", "act-within-policy");
    private static final List<String> COST_CLASS = List.of("none", "low", "medium", "high");
    private static final List<String> FREE_PAID = List.of("free", "paid");
    private static final List<String> RESOLUTION_POLICY = List.of("exact-only");

    private static final List<String> ENVELOPE_FIELDS = List.of(
            "catalogueVersion",
            "id",
            "technicalName",
            "displayName",
            "description",
            "publisher",
            "owner",
            "domain",
            "componentType",
            "family",
            "version",
            "contractVersion",
            "status",
            "lifecycleState",
            "evidence",
            "extensions");
    private static final Set<String> ENVELOPE = Set.copyOf(ENVELOPE_FIELDS);
    private static final Set<String> EXTENSIONS = Set.copyOf(EXTENSION_BLOCKS);
    private static final Set<String> COMPONENT_TYPE_SET = Set.copyOf(COMPONENT_TYPES);
    private static final Set<String> FAMILY_SET = Set.copyOf(FAMILIES);
    private static final Set<String> STATUS_SET = Set.copyOf(STATUSES);
    private static final Set<String> LIFECYCLE_SET = Set.copyOf(LIFECYCLE_STATES);

    private static final Pattern CATALOGUE_ID = Pattern.compile(
            "^authority\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$");
    static final Pattern EXACT_VERSION = Pattern.compile("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)$");
    private static final Pattern DOMAIN_TOKEN = Pattern.compile("^[a-z][a-z0-9]*(?:-[a-z0-9]+)*$");
    private static final Pattern PERMISSION_ID = Pattern.compile("^[a-z][a-z0-9_]*(?:\\.[a-z][a-z0-9_]*)+$");
    private static final Pattern SYMBOLIC_ID = Pattern.compile("^[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*$");

    private static final List<Pattern> PROHIBITED_CONTENT = List.of(
            Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----"),
            Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b"),
            Pattern.compile("\\bgh[pousr]_[A-Za-z0-9]{20,}\\b"),
            Pattern.compile("\\bxox[abprs]-[A-Za-z0-9-]{10,}\\b"),
            Pattern.compile("\\bsk-[A-Za-z0-9_-]{20,}\\b"),
            Pattern.compile("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b"),
            Pattern.compile("\\b(?:javascript|vbscript):", Pattern.CASE_INSENSITIVE),
            Pattern.compile("https?://\\S+\\.(?:js|mjs|cjs|class|jar|exe|dll|ps1|sh)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(?:eval|process\\.exit|require)\\s*\\("));

    private final String descriptor;
    private String recordId;
    private String lifecycleState;
    private List<String> requiredPermissions = List.of();
    private List<CatalogueRecord.DependencyRef> requiredCapabilities = List.of();
    private List<CatalogueRecord.DependencyRef> optionalCapabilities = List.of();
    private List<CatalogueRecord.DependencyRef> requiredModules = List.of();
    private List<CatalogueRecord.DependencyRef> platformVersions = List.of();
    private List<CatalogueRecord.DependencyRef> incompatibilities = List.of();
    private List<String> dependencyConstraints = List.of();
    private String resolutionPolicy;

    private CatalogueRecordValidator(String descriptor) {
        this.descriptor = descriptor;
    }

    public static CatalogueRecord validate(JsonNode root, String descriptor) {
        return new CatalogueRecordValidator(descriptor).run(root);
    }

    private CatalogueRecord run(JsonNode root) {
        if (root == null || !root.isObject()) throw fail(Code.INVALID_RECORD);
        scanContent(root);
        for (Map.Entry<String, JsonNode> property : root.properties()) {
            if (!ENVELOPE.contains(property.getKey())) throw fail(Code.UNKNOWN_FIELD);
        }
        for (String field : ENVELOPE_FIELDS) {
            if (root.get(field) == null) throw fail(Code.MISSING_FIELD);
        }
        JsonNode dialect = root.get("catalogueVersion");
        if (!dialect.isTextual() || !DIALECT_VERSION.equals(dialect.asString())) {
            throw fail(Code.DIALECT_VERSION_UNSUPPORTED);
        }
        String id = catalogueId(root.get("id"));
        String technicalName = string(root.get("technicalName"), 128, null, Code.INVALID_FIELD);
        String displayName = string(root.get("displayName"), 128, null, Code.INVALID_FIELD);
        String description = string(root.get("description"), MAX_TEXT, null, Code.INVALID_FIELD);
        String publisher = string(root.get("publisher"));
        String owner = string(root.get("owner"));
        String domain = string(root.get("domain"), 64, DOMAIN_TOKEN, Code.INVALID_FIELD);
        String componentType = enumValue(root.get("componentType"), COMPONENT_TYPES, COMPONENT_TYPE_SET);
        String family = enumValue(root.get("family"), FAMILIES, FAMILY_SET);
        String version = version(root.get("version"));
        String contractVersion = version(root.get("contractVersion"));
        String status = enumValue(root.get("status"), STATUSES, STATUS_SET);
        String state = enumValue(root.get("lifecycleState"), LIFECYCLE_STATES, LIFECYCLE_SET);
        recordId = id;
        lifecycleState = state;
        List<String> evidence = evidence(root.get("evidence"), status);
        extensions(root.get("extensions"));
        uccRules(root);
        return new CatalogueRecord(
                DIALECT_VERSION,
                id,
                technicalName,
                displayName,
                description,
                publisher,
                owner,
                domain,
                componentType,
                family,
                version,
                contractVersion,
                status,
                state,
                evidence,
                requiredPermissions,
                new CatalogueRecord.DependencyFacts(
                        requiredCapabilities,
                        optionalCapabilities,
                        requiredModules,
                        platformVersions,
                        incompatibilities,
                        dependencyConstraints,
                        resolutionPolicy));
    }

    private void scanContent(JsonNode value) {
        if (value == null) return;
        if (value.isTextual()) {
            String text = value.asString();
            for (Pattern prohibited : PROHIBITED_CONTENT) {
                if (prohibited.matcher(text).find()) throw fail(Code.PROHIBITED_CONTENT);
            }
            return;
        }
        if (value.isArray()) {
            for (JsonNode item : value) scanContent(item);
            return;
        }
        if (value.isObject()) {
            for (Map.Entry<String, JsonNode> property : value.properties()) scanContent(property.getValue());
        }
    }

    private List<String> evidence(JsonNode value, String status) {
        if (value == null || !value.isArray()) throw fail(Code.INVALID_FIELD);
        List<String> entries = new ArrayList<>();
        List<String> concrete = new ArrayList<>();
        for (JsonNode item : value) {
            if (item == null || !item.isTextual()) throw fail(Code.INVALID_FIELD);
            String entry = item.asString();
            if (blank(entry)) throw fail(Code.INVALID_FIELD);
            entries.add(entry);
            if (!trim(entry).equals(UNKNOWN)) concrete.add(entry);
        }
        if ("EXISTANT".equals(status)) {
            if (concrete.isEmpty()) throw fail(Code.EXISTANT_WITHOUT_EVIDENCE);
        } else if (entries.isEmpty()) {
            throw fail(Code.INVALID_FIELD);
        }
        return entries;
    }

    private void extensions(JsonNode value) {
        if (value == null || !value.isObject()) throw fail(Code.INVALID_FIELD);
        for (Map.Entry<String, JsonNode> property : value.properties()) {
            String name = property.getKey();
            if (!EXTENSIONS.contains(name)) throw fail(Code.UNKNOWN_EXTENSION_FAMILY);
            JsonNode block = property.getValue();
            if (block == null || !block.isObject()) throw fail(Code.INVALID_BLOCK);
            switch (name) {
                case "taxonomy" -> taxonomy(block);
                case "functional" -> functional(block);
                case "input" -> input(block);
                case "output" -> output(block);
                case "connectivity" -> connectivity(block);
                case "automation" -> automation(block);
                case "ai" -> ai(block);
                case "security" -> security(block);
                case "dependency" -> dependency(block);
                case "ui" -> ui(block);
                case "lifecycle" -> lifecycle(block);
                case "commercial" -> commercial(block);
                case "operational" -> operational(block);
                default -> throw fail(Code.UNKNOWN_EXTENSION_FAMILY);
            }
        }
    }

    private void taxonomy(JsonNode block) {
        keys(block, Set.of("category", "subcategory", "parent", "tags", "persona", "applicationContext"));
        required(block, List.of("category"));
        if (block.get("category") != null) string(block.get("category"), 128, null, Code.INVALID_FIELD);
        if (block.get("subcategory") != null) string(block.get("subcategory"), 128, null, Code.INVALID_FIELD);
        if (block.get("parent") != null) catalogueId(block.get("parent"));
        if (block.get("tags") != null) {
            JsonNode tags = block.get("tags");
            if (!tags.isObject()) throw fail(Code.INVALID_FIELD);
            keys(tags, Set.of("industry", "country", "functional", "technical"));
            for (String key : List.of("industry", "country", "functional", "technical")) {
                if (tags.get(key) != null) strings(tags.get(key));
            }
        }
        if (block.get("persona") != null) strings(block.get("persona"));
        if (block.get("applicationContext") != null) strings(block.get("applicationContext"));
    }

    private void functional(JsonNode block) {
        keys(
                block,
                Set.of(
                        "purpose",
                        "capabilityKind",
                        "useCases",
                        "preconditions",
                        "postconditions",
                        "operations",
                        "limitations",
                        "outcomes"));
        required(block, List.of("purpose"));
        if (block.get("purpose") != null) string(block.get("purpose"));
        if (block.get("capabilityKind") != null) {
            JsonNode kind = block.get("capabilityKind");
            if (!kind.isTextual() || !CAPABILITY_KINDS.contains(kind.asString())) throw fail(Code.INVALID_ENUM);
        }
        for (String key :
                List.of("useCases", "preconditions", "postconditions", "operations", "limitations", "outcomes")) {
            if (block.get(key) != null) strings(block.get(key));
        }
    }

    private void input(JsonNode block) {
        keys(block, Set.of("schemaRef", "items"));
        required(block, List.of("items"));
        if (block.get("schemaRef") != null) string(block.get("schemaRef"));
        if (block.get("items") != null) {
            itemList(
                    block.get("items"),
                    List.of("identifier", "type", "required", "sensitivity", "schemaRef"),
                    Set.of(
                            "identifier",
                            "type",
                            "required",
                            "validation",
                            "safeDefault",
                            "constraints",
                            "sensitivity",
                            "schemaRef"));
        }
    }

    private void output(JsonNode block) {
        keys(
                block,
                Set.of(
                        "schemaRef",
                        "items",
                        "successConditions",
                        "errorConditions",
                        "errorModelRef",
                        "resultSemantics"));
        required(block, List.of("items", "resultSemantics"));
        if (block.get("schemaRef") != null) string(block.get("schemaRef"));
        if (block.get("items") != null) {
            itemList(
                    block.get("items"),
                    List.of("identifier", "type", "sensitivity", "schemaRef"),
                    Set.of("identifier", "type", "sensitivity", "schemaRef"));
        }
        if (block.get("successConditions") != null) strings(block.get("successConditions"));
        if (block.get("errorConditions") != null) strings(block.get("errorConditions"));
        if (block.get("errorModelRef") != null) string(block.get("errorModelRef"));
        if (block.get("resultSemantics") != null) string(block.get("resultSemantics"));
    }

    private void itemList(JsonNode value, List<String> requiredKeys, Set<String> allowedKeys) {
        if (value == null || !value.isArray() || value.isEmpty()) throw fail(Code.INVALID_BLOCK);
        for (JsonNode item : value) {
            if (item == null || !item.isObject()) throw fail(Code.INVALID_BLOCK);
            keys(item, allowedKeys);
            required(item, requiredKeys);
            if (item.get("identifier") != null) string(item.get("identifier"), 128, null, Code.INVALID_FIELD);
            if (item.get("type") != null) string(item.get("type"), 128, null, Code.INVALID_FIELD);
            if (item.get("required") != null) bool(item.get("required"));
            if (item.get("validation") != null) string(item.get("validation"), 256, null, Code.INVALID_FIELD);
            if (item.get("safeDefault") != null) string(item.get("safeDefault"));
            if (item.get("constraints") != null) strings(item.get("constraints"));
            if (item.get("sensitivity") != null) {
                JsonNode sensitivity = item.get("sensitivity");
                if (!sensitivity.isTextual() || !SENSITIVITY.contains(sensitivity.asString())) {
                    throw fail(Code.INVALID_ENUM);
                }
            }
            if (item.get("schemaRef") != null) string(item.get("schemaRef"));
        }
    }

    private void connectivity(JsonNode block) {
        List<String> fields = List.of(
                "commands",
                "queries",
                "publishedEvents",
                "consumedEvents",
                "apiOperations",
                "webhooks",
                "protocols",
                "connectors",
                "triggers",
                "actions",
                "externalDependencies");
        keys(block, Set.copyOf(fields));
        for (String key : fields) if (block.get(key) != null) strings(block.get(key));
    }

    private void automation(JsonNode block) {
        keys(
                block,
                Set.of(
                        "commanderCompatible",
                        "triggerTypes",
                        "actionTypes",
                        "conditions",
                        "mappings",
                        "retry",
                        "idempotency",
                        "timeout",
                        "compensation",
                        "approval",
                        "executionRestrictions"));
        for (String key : List.of("commanderCompatible", "approval")) {
            if (block.get(key) != null) bool(block.get(key));
        }
        for (String key : List.of("triggerTypes", "actionTypes", "conditions", "mappings", "executionRestrictions")) {
            if (block.get(key) != null) strings(block.get(key));
        }
        for (String key : List.of("retry", "timeout", "compensation")) {
            if (block.get(key) != null) string(block.get(key), 256, null, Code.INVALID_FIELD);
        }
        if (block.get("idempotency") != null) {
            JsonNode idempotency = block.get("idempotency");
            if (!idempotency.isTextual() || !IDEMPOTENCY.contains(idempotency.asString())) {
                throw fail(Code.INVALID_ENUM);
            }
        }
    }

    private void ai(JsonNode block) {
        keys(
                block,
                Set.of(
                        "semanticDescription",
                        "supportedTasks",
                        "authorizedTools",
                        "context",
                        "schemas",
                        "confidence",
                        "humanReview",
                        "prohibitedOperations",
                        "exposureClass",
                        "modelConstraints",
                        "costClass",
                        "agentCompatibility"));
        if (block.get("semanticDescription") != null) string(block.get("semanticDescription"));
        for (String key : List.of("supportedTasks", "context", "schemas", "prohibitedOperations", "modelConstraints")) {
            if (block.get(key) != null) strings(block.get(key));
        }
        if (block.get("authorizedTools") != null) catalogueRefs(block.get("authorizedTools"));
        if (block.get("confidence") != null) string(block.get("confidence"), 256, null, Code.INVALID_FIELD);
        if (block.get("humanReview") != null) bool(block.get("humanReview"));
        if (block.get("exposureClass") != null) {
            JsonNode exposure = block.get("exposureClass");
            if (!exposure.isTextual() || !EXPOSURE_CLASS.contains(exposure.asString())) {
                throw fail(Code.INVALID_ENUM);
            }
        }
        if (block.get("costClass") != null) {
            JsonNode cost = block.get("costClass");
            if (!cost.isTextual() || !COST_CLASS.contains(cost.asString())) throw fail(Code.INVALID_ENUM);
        }
        if (block.get("agentCompatibility") != null) {
            string(block.get("agentCompatibility"), 256, null, Code.INVALID_FIELD);
        }
    }

    private void security(JsonNode block) {
        keys(
                block,
                Set.of(
                        "requiredPermissions",
                        "policyScopes",
                        "tenantContext",
                        "dataClassification",
                        "sensitiveHandling",
                        "auditRequirement",
                        "trustLevel",
                        "network",
                        "resourceLimits",
                        "approvals"));
        if (block.get("requiredPermissions") != null)
            requiredPermissions = permissions(block.get("requiredPermissions"));
        if (block.get("policyScopes") != null) strings(block.get("policyScopes"));
        if (block.get("tenantContext") != null) {
            JsonNode tenant = block.get("tenantContext");
            if (!tenant.isTextual() || !TENANT_CONTEXT.contains(tenant.asString())) throw fail(Code.INVALID_ENUM);
        }
        if (block.get("dataClassification") != null) {
            JsonNode classification = block.get("dataClassification");
            if (!classification.isTextual() || !SENSITIVITY.contains(classification.asString())) {
                throw fail(Code.INVALID_ENUM);
            }
        }
        if (block.get("sensitiveHandling") != null) string(block.get("sensitiveHandling"));
        if (block.get("auditRequirement") != null) {
            JsonNode audit = block.get("auditRequirement");
            if (!audit.isTextual() || !AUDIT_REQUIREMENT.contains(audit.asString())) throw fail(Code.INVALID_ENUM);
        }
        if (block.get("trustLevel") != null) {
            JsonNode trust = block.get("trustLevel");
            if (!trust.isTextual() || !TRUST_LEVEL.contains(trust.asString())) throw fail(Code.INVALID_ENUM);
        }
        if (block.get("network") != null) string(block.get("network"), 256, null, Code.INVALID_FIELD);
        if (block.get("resourceLimits") != null) strings(block.get("resourceLimits"));
        if (block.get("approvals") != null) strings(block.get("approvals"));
    }

    private List<String> permissions(JsonNode value) {
        if (value == null || !value.isArray()) throw fail(Code.INVALID_FIELD);
        List<String> result = new ArrayList<>();
        for (JsonNode item : value) {
            if (item == null || !item.isTextual()) throw fail(Code.INVALID_PERMISSION_ID);
            String permission = item.asString();
            if (permission.length() < 3
                    || permission.length() > 128
                    || !PERMISSION_ID.matcher(permission).matches()) {
                throw fail(Code.INVALID_PERMISSION_ID);
            }
            result.add(permission);
        }
        return List.copyOf(result);
    }

    private void dependency(JsonNode block) {
        keys(
                block,
                Set.of(
                        "requiredCapabilities",
                        "optionalCapabilities",
                        "requiredModules",
                        "platformVersions",
                        "incompatibilities",
                        "constraints",
                        "resolutionPolicy"));
        if (block.get("requiredCapabilities") != null) {
            requiredCapabilities = dependencyList(block.get("requiredCapabilities"), true, true);
        }
        if (block.get("optionalCapabilities") != null) {
            optionalCapabilities = dependencyList(block.get("optionalCapabilities"), true, true);
        }
        if (block.get("requiredModules") != null) {
            requiredModules = dependencyList(block.get("requiredModules"), false, false);
        }
        if (block.get("platformVersions") != null) {
            platformVersions = dependencyList(block.get("platformVersions"), false, false);
        }
        if (block.get("incompatibilities") != null) {
            incompatibilities = dependencyList(block.get("incompatibilities"), true, false);
        }
        if (block.get("constraints") != null) {
            dependencyConstraints = strings(block.get("constraints"));
        }
        if (block.get("resolutionPolicy") != null) {
            JsonNode policy = block.get("resolutionPolicy");
            if (!policy.isTextual() || !RESOLUTION_POLICY.contains(policy.asString())) throw fail(Code.INVALID_ENUM);
            resolutionPolicy = policy.asString();
        }
    }

    private List<CatalogueRecord.DependencyRef> dependencyList(JsonNode value, boolean capability, boolean selfCheck) {
        if (value == null || !value.isArray()) throw fail(Code.INVALID_FIELD);
        List<CatalogueRecord.DependencyRef> refs = new ArrayList<>();
        for (JsonNode item : value) {
            if (item == null || !item.isObject()) throw fail(Code.INVALID_FIELD);
            keys(item, Set.of("id", "version"));
            required(item, List.of("id", "version"));
            String id;
            if (capability) {
                id = catalogueId(item.get("id"));
                if (selfCheck && id.equals(recordId)) {
                    throw fail(Code.SELF_DEPENDENCY);
                }
            } else {
                id = string(item.get("id"), 64, SYMBOLIC_ID, Code.INVALID_FIELD);
            }
            String version = version(item.get("version"));
            refs.add(new CatalogueRecord.DependencyRef(id, version));
        }
        return List.copyOf(refs);
    }

    private void ui(JsonNode block) {
        List<String> fields = List.of(
                "navigation",
                "screens",
                "forms",
                "tables",
                "components",
                "menus",
                "actions",
                "widgets",
                "localization",
                "accessibility",
                "responsiveBehavior",
                "compatibility");
        keys(block, Set.copyOf(fields));
        for (String key : fields) if (block.get(key) != null) strings(block.get(key));
    }

    private void lifecycle(JsonNode block) {
        keys(block, Set.of("state"));
        required(block, List.of("state"));
        if (block.get("state") != null) {
            JsonNode state = block.get("state");
            if (!state.isTextual() || !LIFECYCLE_SET.contains(state.asString())) throw fail(Code.INVALID_ENUM);
            if (lifecycleState != null && !state.asString().equals(lifecycleState)) {
                throw fail(Code.LIFECYCLE_STATE_CONFLICT);
            }
        }
    }

    private void commercial(JsonNode block) {
        keys(
                block,
                Set.of(
                        "category",
                        "freePaid",
                        "licenseModel",
                        "subscriptionCompatible",
                        "entitlementRef",
                        "metering",
                        "quotas",
                        "trial",
                        "marketplaceState"));
        for (String key : List.of("category", "licenseModel", "metering", "marketplaceState")) {
            if (block.get(key) != null) string(block.get(key), 128, null, Code.INVALID_FIELD);
        }
        if (block.get("freePaid") != null) {
            JsonNode freePaid = block.get("freePaid");
            if (!freePaid.isTextual() || !FREE_PAID.contains(freePaid.asString())) throw fail(Code.INVALID_ENUM);
        }
        if (block.get("subscriptionCompatible") != null) {
            bool(block.get("subscriptionCompatible"));
        }
        for (String key : List.of("entitlementRef", "trial")) {
            if (block.get(key) != null) string(block.get(key), 256, null, Code.INVALID_FIELD);
        }
        if (block.get("quotas") != null) strings(block.get("quotas"));
    }

    private void operational(JsonNode block) {
        List<String> refs = List.of(
                "implementationBindingRef",
                "healthRef",
                "metricsRef",
                "logsRef",
                "tracingRef",
                "executionLimits",
                "recoveryRef",
                "backupRef",
                "availabilityTarget");
        Set<String> allowed = new HashSet<>(refs);
        allowed.add("resources");
        allowed.add("operationalDependencies");
        keys(block, Set.copyOf(allowed));
        for (String key : refs) {
            if (block.get(key) != null) string(block.get(key), 512, null, Code.INVALID_FIELD);
        }
        for (String key : List.of("resources", "operationalDependencies")) {
            if (block.get(key) != null) strings(block.get(key));
        }
    }

    private void uccRules(JsonNode root) {
        JsonNode extensions = root.get("extensions");
        if (extensions == null || !extensions.isObject()) return;
        JsonNode functional = extensions.get("functional");
        JsonNode securityBlock = extensions.get("security");
        if (functional == null || !functional.isObject()) return;
        JsonNode capabilityKind = functional.get("capabilityKind");
        if (capabilityKind == null || !capabilityKind.isTextual() || !"mutation".equals(capabilityKind.asString())) {
            return;
        }
        JsonNode security = securityBlock != null && securityBlock.isObject() ? securityBlock : null;
        JsonNode required = security == null ? null : security.get("requiredPermissions");
        if (required == null || !required.isArray() || required.isEmpty()) {
            throw fail(Code.MUTATION_PERMISSION_REQUIRED);
        }
        JsonNode audit = security.get("auditRequirement");
        if (audit == null || !audit.isTextual() || "none".equals(audit.asString())) {
            throw fail(Code.MUTATION_AUDIT_REQUIRED);
        }
    }

    private String catalogueId(JsonNode value) {
        if (value == null || !value.isTextual()) throw fail(Code.INVALID_IDENTIFIER);
        String id = value.asString();
        if (id.length() > MAX_CATALOGUE_ID_LENGTH || !CATALOGUE_ID.matcher(id).matches()) {
            throw fail(Code.INVALID_IDENTIFIER);
        }
        String[] segments = id.split("\\.");
        int sum = 0;
        for (int index = 1; index < segments.length; index++) sum += segments[index].length();
        if (sum > SEGMENT_BUDGET) throw fail(Code.INVALID_IDENTIFIER);
        return id;
    }

    private void catalogueRefs(JsonNode value) {
        if (value == null || !value.isArray()) throw fail(Code.INVALID_FIELD);
        for (JsonNode item : value) catalogueId(item);
    }

    private String version(JsonNode value) {
        return string(value, 32, EXACT_VERSION, Code.INVALID_VERSION);
    }

    private String enumValue(JsonNode value, List<String> allowed, Set<String> allowedSet) {
        if (value == null || !value.isTextual() || !allowedSet.contains(value.asString())) {
            throw fail(Code.INVALID_ENUM);
        }
        return value.asString();
    }

    private String string(JsonNode value) {
        return string(value, MAX_TEXT, null, Code.INVALID_FIELD);
    }

    private String string(JsonNode value, int max, Pattern pattern, Code code) {
        if (value == null || !value.isTextual()) throw fail(code);
        String text = value.asString();
        if (blank(text)) throw fail(code);
        if (text.length() > max) throw fail(code);
        if (pattern != null && !pattern.matcher(text).matches()) throw fail(code);
        return text;
    }

    // Mirrors the trim() of the test-only JavaScript reference, which also strips Unicode spaces.
    private static boolean trimChar(char c) {
        return c == ' ' || (c >= '\t' && c <= '\r') || c == '\uFEFF' || Character.isSpaceChar(c);
    }

    private static String trim(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && trimChar(text.charAt(start))) start++;
        while (end > start && trimChar(text.charAt(end - 1))) end--;
        return text.substring(start, end);
    }

    private static boolean blank(String text) {
        return trim(text).isEmpty();
    }

    private void bool(JsonNode value) {
        if (value == null || !value.isBoolean()) throw fail(Code.INVALID_FIELD);
    }

    private List<String> strings(JsonNode value) {
        if (value == null || !value.isArray()) throw fail(Code.INVALID_FIELD);
        List<String> entries = new ArrayList<>();
        for (JsonNode item : value) entries.add(string(item));
        return List.copyOf(entries);
    }

    private void keys(JsonNode block, Set<String> allowed) {
        for (Map.Entry<String, JsonNode> property : block.properties()) {
            if (!allowed.contains(property.getKey())) throw fail(Code.UNKNOWN_FIELD);
        }
    }

    private void required(JsonNode block, List<String> required) {
        for (String field : required) {
            if (block.get(field) == null) throw fail(Code.MISSING_FIELD);
        }
    }

    private CatalogueRecordException fail(Code code) {
        return new CatalogueRecordException(code, descriptor);
    }
}
