package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CatalogueRecord;
import com.authoritypro.platform.runtime.application.CatalogueRecordException;
import com.authoritypro.platform.runtime.application.CatalogueRecordException.Code;
import com.authoritypro.platform.runtime.application.CatalogueRecordValidator;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.json.JsonMapper;

class CatalogueRecordValidatorTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();

    private static final String BASE_RECORD =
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

    private static final String MUTATION_RECORD =
            """
            {
              "catalogueVersion": "0.1.0",
              "id": "authority.business.sales.orders.confirm",
              "technicalName": "salesOrdersConfirm",
              "displayName": "Confirm sales order",
              "description": "Illustrative declaration of a sales order confirmation capability; inert example, no implementation.",
              "publisher": "AUTHORITY Sales",
              "owner": "Sales",
              "domain": "sales",
              "componentType": "Capability",
              "family": "F02",
              "version": "1.0.0",
              "contractVersion": "1.0.0",
              "status": "DOCUMENTÉ",
              "lifecycleState": "Draft",
              "evidence": ["UNKNOWN — REQUIRES VERIFICATION"],
              "extensions": {
                "functional": {
                  "purpose": "Confirm a sales order by its identifier.",
                  "capabilityKind": "mutation",
                  "preconditions": ["Order exists in the current tenant."],
                  "postconditions": ["Order status becomes confirmed."]
                },
                "input": {
                  "schemaRef": "contract:sales.orders.confirm.input@1.0.0",
                  "items": [
                    {
                      "identifier": "orderId",
                      "type": "string",
                      "required": true,
                      "sensitivity": "confidential",
                      "schemaRef": "contract:sales.orders.confirm.input.orderId@1.0.0"
                    }
                  ]
                },
                "output": {
                  "schemaRef": "contract:sales.orders.confirm.output@1.0.0",
                  "items": [
                    {
                      "identifier": "orderId",
                      "type": "string",
                      "sensitivity": "internal",
                      "schemaRef": "contract:sales.orders.confirm.output.orderId@1.0.0"
                    }
                  ],
                  "successConditions": ["Order status is confirmed."],
                  "errorConditions": ["ORDER_NOT_FOUND", "ORDER_ALREADY_CONFIRMED"],
                  "errorModelRef": "platform.http.rfc9457",
                  "resultSemantics": "Returns the confirmed order identifier."
                },
                "security": {
                  "requiredPermissions": ["sales.order.confirm"],
                  "tenantContext": "required",
                  "dataClassification": "confidential",
                  "auditRequirement": "standard"
                },
                "automation": {
                  "idempotency": "idempotent-key",
                  "timeout": "5s",
                  "retry": "none"
                },
                "dependency": {
                  "resolutionPolicy": "exact-only"
                },
                "operational": {
                  "implementationBindingRef": "provider:sales-orders#confirm",
                  "healthRef": "provider:sales-orders.health",
                  "metricsRef": "provider:sales-orders.metrics",
                  "logsRef": "provider:sales-orders.logs",
                  "tracingRef": "provider:sales-orders.tracing",
                  "executionLimits": "single order per call"
                }
              }
            }
            """;

    private static final String FULL_EXTENSIONS =
            """
            {
              "taxonomy": {
                "category": "platform",
                "subcategory": "runtime",
                "parent": "authority.f01.platform.runtime.lifecycle-read",
                "tags": {
                  "industry": ["platform"],
                  "country": ["IT"],
                  "functional": ["runtime"],
                  "technical": ["catalogue"]
                },
                "persona": ["architect"],
                "applicationContext": ["startup"]
              },
              "functional": {
                "purpose": "Read the lifecycle state.",
                "capabilityKind": "read",
                "useCases": ["Inspect state."],
                "operations": ["metadata.read"]
              },
              "input": {
                "schemaRef": "contract:lifecycle.read.input@0.1.0",
                "items": [
                  {
                    "identifier": "id",
                    "type": "string",
                    "required": true,
                    "validation": "catalogue-id",
                    "safeDefault": "none",
                    "constraints": ["max 128"],
                    "sensitivity": "internal",
                    "schemaRef": "contract:lifecycle.read.input.id@0.1.0"
                  }
                ]
              },
              "output": {
                "schemaRef": "contract:lifecycle.read.output@0.1.0",
                "items": [
                  {
                    "identifier": "state",
                    "type": "string",
                    "sensitivity": "internal",
                    "schemaRef": "contract:lifecycle.read.output.state@0.1.0"
                  }
                ],
                "successConditions": ["State is returned."],
                "errorConditions": ["CAPABILITY_UNKNOWN"],
                "errorModelRef": "platform.http.rfc9457",
                "resultSemantics": "Returns metadata state."
              },
              "connectivity": {
                "commands": ["lifecycle.read"],
                "queries": ["lifecycle.read"],
                "protocols": ["in-process"]
              },
              "automation": {
                "commanderCompatible": true,
                "triggerTypes": ["manual"],
                "actionTypes": ["read"],
                "conditions": ["declared"],
                "mappings": ["state"],
                "retry": "none",
                "idempotency": "not-applicable",
                "timeout": "1s",
                "compensation": "none",
                "approval": false,
                "executionRestrictions": ["metadata-only"]
              },
              "ai": {
                "semanticDescription": "Reads lifecycle metadata.",
                "supportedTasks": ["inspect"],
                "authorizedTools": ["authority.f01.platform.runtime.lifecycle-read"],
                "context": ["metadata"],
                "schemas": ["contract:lifecycle.read.output@0.1.0"],
                "confidence": "deterministic",
                "humanReview": false,
                "prohibitedOperations": ["mutation"],
                "exposureClass": "read-only",
                "modelConstraints": ["none"],
                "costClass": "none",
                "agentCompatibility": "read-tools"
              },
              "security": {
                "requiredPermissions": ["platform.inventory.read"],
                "policyScopes": ["control-plane"],
                "tenantContext": "required",
                "dataClassification": "internal",
                "sensitiveHandling": "none",
                "auditRequirement": "standard",
                "trustLevel": "first-party",
                "network": "none",
                "resourceLimits": ["bounded"],
                "approvals": ["none"]
              },
              "dependency": {
                "requiredCapabilities": [],
                "optionalCapabilities": [],
                "requiredModules": [{ "id": "runtime", "version": "0.1.0" }],
                "platformVersions": [{ "id": "authority-pro", "version": "0.1.0" }],
                "incompatibilities": [],
                "constraints": ["exact-only"],
                "resolutionPolicy": "exact-only"
              },
              "ui": {
                "navigation": ["authority.f01.inventory"],
                "screens": ["inventory"],
                "forms": [],
                "tables": [],
                "components": [],
                "menus": [],
                "actions": [],
                "widgets": [],
                "localization": ["fr"],
                "accessibility": ["wcag"],
                "responsiveBehavior": ["adaptive"],
                "compatibility": ["web"]
              },
              "lifecycle": { "state": "Draft" },
              "commercial": {
                "category": "platform",
                "freePaid": "free",
                "licenseModel": "platform",
                "subscriptionCompatible": true,
                "entitlementRef": "entitlement:platform",
                "metering": "none",
                "quotas": ["none"],
                "trial": "none",
                "marketplaceState": "internal"
              },
              "operational": {
                "implementationBindingRef": "provider:runtime#read",
                "healthRef": "provider:runtime.health",
                "metricsRef": "provider:runtime.metrics",
                "logsRef": "provider:runtime.logs",
                "tracingRef": "provider:runtime.tracing",
                "executionLimits": "metadata only",
                "recoveryRef": "none",
                "backupRef": "none",
                "availabilityTarget": "best-effort",
                "resources": ["cpu"],
                "operationalDependencies": ["runtime"]
              }
            }
            """;

    private static String withExtensions(String blocks) {
        return BASE_RECORD.replace("\"extensions\": {}", "\"extensions\": " + blocks);
    }

    private static CatalogueRecord validate(String json) {
        return CatalogueRecordValidator.validate(MAPPER.readTree(json), "record.json");
    }

    private static Code rejected(String json) {
        CatalogueRecordException failure = assertThrows(CatalogueRecordException.class, () -> validate(json));
        return failure.code();
    }

    @Test
    void acceptsReadAndMutationDeclarations() {
        CatalogueRecord read = validate(BASE_RECORD);
        assertEquals("authority.f01.platform.runtime.lifecycle-read", read.id());
        assertEquals("F01", read.family());
        assertEquals("Draft", read.lifecycleState());
        assertEquals(List.of(CatalogueRecordValidator.UNKNOWN), read.evidence());
        assertTrue(read.requiredPermissions().isEmpty());

        CatalogueRecord mutation = validate(MUTATION_RECORD);
        assertEquals("authority.business.sales.orders.confirm", mutation.id());
        assertEquals("1.0.0", mutation.version());
        assertEquals(List.of("sales.order.confirm"), mutation.requiredPermissions());
    }

    @Test
    void rejectsNonObjectAndEnvelopeDefects() {
        assertEquals(Code.INVALID_RECORD, rejected("[]"));
        assertEquals(Code.INVALID_RECORD, rejected("null"));
        assertEquals(
                Code.UNKNOWN_FIELD,
                rejected(BASE_RECORD.replace(
                        "\"domain\": \"runtime\",", "\"domain\": \"runtime\", \"customProperties\": {},")));
        assertEquals(
                Code.MISSING_FIELD, rejected(BASE_RECORD.replace("\"publisher\": \"AUTHORITY Architecture\",", "")));
        assertEquals(
                Code.DIALECT_VERSION_UNSUPPORTED,
                rejected(BASE_RECORD.replace("\"catalogueVersion\": \"0.1.0\"", "\"catalogueVersion\": \"0.2.0\"")));
    }

    @Test
    void rejectsProhibitedContentAnywhere() {
        assertEquals(
                Code.PROHIBITED_CONTENT,
                rejected(BASE_RECORD.replace(
                        "\"displayName\": \"Lifecycle read\"", "\"displayName\": \"Runs process.exit(1) inline\"")));
        assertEquals(
                Code.PROHIBITED_CONTENT,
                rejected(BASE_RECORD.replace(
                        "\"description\": \"Illustrative read-only declaration of a lifecycle state query; inert example, no implementation.\"",
                        "\"description\": \"Loads https://example.invalid/payload.js at startup.\"")));
        assertEquals(
                Code.PROHIBITED_CONTENT,
                rejected(BASE_RECORD.replace(
                        "\"publisher\": \"AUTHORITY Architecture\"", "\"publisher\": \"javascript:alert(1)\"")));
    }

    @Test
    void validatesIdentifiersVersionsAndEnums() {
        assertEquals(
                Code.INVALID_IDENTIFIER,
                rejected(BASE_RECORD.replace(
                        "authority.f01.platform.runtime.lifecycle-read", "authority.sales.orders.confirm")));
        String longId = "authority.f01." + "a".repeat(60) + "." + "b".repeat(60) + ".lifecycle-read";
        assertEquals(
                Code.INVALID_IDENTIFIER,
                rejected(BASE_RECORD.replace("authority.f01.platform.runtime.lifecycle-read", longId)));
        assertEquals(
                Code.INVALID_VERSION, rejected(BASE_RECORD.replace("\"version\": \"0.1.0\"", "\"version\": \"1.0\"")));
        assertEquals(
                Code.INVALID_ENUM,
                rejected(BASE_RECORD.replace("\"componentType\": \"Capability\"", "\"componentType\": \"Gadget\"")));
        assertEquals(Code.INVALID_ENUM, rejected(BASE_RECORD.replace("\"family\": \"F01\"", "\"family\": \"F13\"")));
        assertEquals(
                Code.INVALID_ENUM,
                rejected(BASE_RECORD.replace("\"lifecycleState\": \"Draft\"", "\"lifecycleState\": \"Live\"")));
        assertEquals(
                Code.INVALID_FIELD,
                rejected(BASE_RECORD.replace("\"domain\": \"runtime\"", "\"domain\": \"Runtime!\"")));
    }

    @Test
    void enforcesEvidenceRules() {
        String existing = BASE_RECORD.replace("\"status\": \"DOCUMENTÉ\"", "\"status\": \"EXISTANT\"");
        assertEquals(Code.EXISTANT_WITHOUT_EVIDENCE, rejected(existing));
        CatalogueRecord proof = validate(existing.replace(
                "\"evidence\": [\"UNKNOWN — REQUIRES VERIFICATION\"]",
                "\"evidence\": [\"docs/17-LEVEL-B-CONTRACTS/01-CATALOGUE-RECORD-DIALECT.md\"]"));
        assertEquals(List.of("docs/17-LEVEL-B-CONTRACTS/01-CATALOGUE-RECORD-DIALECT.md"), proof.evidence());
        assertEquals(
                Code.INVALID_FIELD,
                rejected(BASE_RECORD.replace(
                        "\"evidence\": [\"UNKNOWN — REQUIRES VERIFICATION\"]", "\"evidence\": []")));
        assertEquals(
                Code.INVALID_FIELD,
                rejected(BASE_RECORD.replace(
                        "\"evidence\": [\"UNKNOWN — REQUIRES VERIFICATION\"]", "\"evidence\": [\" \"]")));
    }

    @Test
    void acceptsTheFullExtensionGrammar() {
        CatalogueRecord record = validate(withExtensions(FULL_EXTENSIONS));
        assertEquals("authority.f01.platform.runtime.lifecycle-read", record.id());
        assertEquals(List.of("platform.inventory.read"), record.requiredPermissions());
        assertEquals(List.of(CatalogueRecordValidator.UNKNOWN), record.evidence());
    }

    @Test
    void rejectsClosedExtensionGrammarViolations() {
        assertEquals(Code.UNKNOWN_EXTENSION_FAMILY, rejected(withExtensions("{\"billing\": {\"metered\": true}}")));
        assertEquals(Code.INVALID_BLOCK, rejected(withExtensions("{\"functional\": []}")));
        assertEquals(
                Code.UNKNOWN_FIELD,
                rejected(withExtensions("{\"functional\": {\"purpose\": \"x\", \"script\": \"echo\"}}")));
        assertEquals(Code.MISSING_FIELD, rejected(withExtensions("{\"taxonomy\": {}}")));
        assertEquals(Code.INVALID_BLOCK, rejected(withExtensions("{\"input\": {\"items\": []}}")));
        assertEquals(
                Code.MISSING_FIELD, rejected(withExtensions("{\"input\": {\"items\": [{\"identifier\": \"x\"}]}}")));
        assertEquals(Code.INVALID_FIELD, rejected(withExtensions("{\"automation\": {\"approval\": \"yes\"}}")));
        assertEquals(Code.INVALID_ENUM, rejected(withExtensions("{\"security\": {\"trustLevel\": \"self\"}}")));
        assertEquals(
                Code.INVALID_PERMISSION_ID,
                rejected(withExtensions("{\"security\": {\"requiredPermissions\": [\"NotAPermission\"]}}")));
        assertEquals(
                Code.LIFECYCLE_STATE_CONFLICT, rejected(withExtensions("{\"lifecycle\": {\"state\": \"Approved\"}}")));
        assertEquals(
                Code.SELF_DEPENDENCY,
                rejected(
                        withExtensions(
                                "{\"dependency\": {\"requiredCapabilities\": [{\"id\": \"authority.f01.platform.runtime.lifecycle-read\", \"version\": \"0.1.0\"}]}}")));
        assertEquals(
                Code.INVALID_VERSION,
                rejected(withExtensions(
                        "{\"dependency\": {\"requiredModules\": [{\"id\": \"access\", \"version\": \"1\"}]}}")));
        assertEquals(Code.INVALID_IDENTIFIER, rejected(withExtensions("{\"ai\": {\"authorizedTools\": [\"bad\"]}}")));
    }

    @Test
    void enforcesMutationDeclarationRules() {
        assertEquals(
                Code.MUTATION_PERMISSION_REQUIRED,
                rejected(withExtensions(
                        "{\"functional\": {\"purpose\": \"Change state.\", \"capabilityKind\": \"mutation\"}}")));
        assertEquals(
                Code.MUTATION_PERMISSION_REQUIRED,
                rejected(
                        withExtensions(
                                "{\"functional\": {\"purpose\": \"Change state.\", \"capabilityKind\": \"mutation\"}, \"security\": {\"requiredPermissions\": [], \"auditRequirement\": \"standard\"}}")));
        assertEquals(
                Code.MUTATION_AUDIT_REQUIRED,
                rejected(
                        withExtensions(
                                "{\"functional\": {\"purpose\": \"Change state.\", \"capabilityKind\": \"mutation\"}, \"security\": {\"requiredPermissions\": [\"platform.inventory.read\"], \"auditRequirement\": \"none\"}}")));
        assertEquals(
                Code.MUTATION_AUDIT_REQUIRED,
                rejected(
                        withExtensions(
                                "{\"functional\": {\"purpose\": \"Change state.\", \"capabilityKind\": \"mutation\"}, \"security\": {\"requiredPermissions\": [\"platform.inventory.read\"]}}")));
        CatalogueRecord declared = validate(
                withExtensions(
                        "{\"functional\": {\"purpose\": \"Change state.\", \"capabilityKind\": \"mutation\"}, \"security\": {\"requiredPermissions\": [\"platform.inventory.read\"], \"auditRequirement\": \"elevated\"}}"));
        assertEquals(List.of("platform.inventory.read"), declared.requiredPermissions());
    }

    @Test
    void rejectsUnicodeSpaceOnlyTextAndOversizedIdentifiers() {
        assertEquals(
                Code.INVALID_FIELD,
                rejected(BASE_RECORD.replace(
                        "\"evidence\": [\"UNKNOWN — REQUIRES VERIFICATION\"]", "\"evidence\": [\"\u00A0\"]")));
        assertEquals(
                Code.INVALID_FIELD,
                rejected(BASE_RECORD.replace("\"displayName\": \"Lifecycle read\"", "\"displayName\": \"\u00A0\"")));
        String huge = BASE_RECORD.replace(
                "authority.f01.platform.runtime.lifecycle-read", "authority.f01." + "a" + "-a".repeat(30000) + ".b.c");
        assertTrue(huge.getBytes(StandardCharsets.UTF_8).length < CatalogueRecordValidator.MAX_RECORD_BYTES);
        assertEquals(Code.INVALID_IDENTIFIER, rejected(huge));
    }

    @Test
    void exposesClosedDialectConstants() {
        assertEquals("0.1.0", CatalogueRecordValidator.DIALECT_VERSION);
        assertEquals(64 * 1024, CatalogueRecordValidator.MAX_RECORD_BYTES);
        assertEquals(23, CatalogueRecordValidator.COMPONENT_TYPES.size());
        assertEquals(12, CatalogueRecordValidator.FAMILIES.size());
        assertEquals(List.of("EXISTANT", "DOCUMENTÉ", "À CONCEVOIR", "FUTUR"), CatalogueRecordValidator.STATUSES);
        assertEquals(9, CatalogueRecordValidator.LIFECYCLE_STATES.size());
        assertEquals(13, CatalogueRecordValidator.EXTENSION_BLOCKS.size());
    }
}
