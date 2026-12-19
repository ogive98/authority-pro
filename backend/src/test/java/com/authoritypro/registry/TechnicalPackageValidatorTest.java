package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.CapabilityRegistryAssembler;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.TupleFact;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import com.authoritypro.platform.runtime.application.ModuleCatalogueAssembler;
import com.authoritypro.platform.runtime.application.ModuleManifest;
import com.authoritypro.platform.runtime.application.TechnicalPackageValidator;
import com.authoritypro.platform.runtime.application.TechnicalPackageValidator.PackageFacts;
import com.authoritypro.platform.runtime.application.TechnicalPackageValidator.PackageValidationResult;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.json.JsonMapper;

class TechnicalPackageValidatorTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();
    private static final CapabilityRegistryAssembler ASSEMBLER = new CapabilityRegistryAssembler();
    private static final TechnicalPackageValidator VALIDATOR = new TechnicalPackageValidator();
    private static final String ALPHA = "authority.f01.platform.runtime.alpha";
    private static final String BETA = "authority.f01.platform.runtime.beta";
    private static final String DELTA = "authority.f01.platform.runtime.delta";
    private static final String PACKAGE = "authority.f01.platform.runtime.package";
    private static final String PROVENANCE = "release:2026-12-18";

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
            List.of("evidence:release/2026-12-18"),
            "2026-12-18");

    private static byte[] bytes(String content) {
        return content.getBytes(StandardCharsets.UTF_8);
    }

    private static Map<String, byte[]> descriptors(String... namesAndJson) {
        Map<String, byte[]> map = new LinkedHashMap<>();
        for (int index = 0; index < namesAndJson.length; index += 2) {
            map.put(namesAndJson[index], bytes(namesAndJson[index + 1]));
        }
        return map;
    }

    private static String record(String id, String contractVersion, String extensions, String owner) {
        return RECORD.replace("authority.f01.platform.runtime.lifecycle-read", id)
                .replace("\"contractVersion\": \"0.1.0\"", "\"contractVersion\": \"" + contractVersion + "\"")
                .replace("\"extensions\": {}", "\"extensions\": " + extensions)
                .replace("\"owner\": \"Runtime\"", "\"owner\": \"" + owner + "\"");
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

    private static CapabilityRegistry registry(Map<String, byte[]> input) {
        return ASSEMBLER.assemble(input, modules(), MAPPER);
    }

    private static PackageFacts facts(
            List<String> catalogueRefs,
            List<String> dependencyRefs,
            List<String> tupleRefs,
            List<String> uiRefs,
            String manifestRef,
            String provenanceRef) {
        return new PackageFacts(
                PACKAGE,
                "0.1.0",
                manifestRef,
                catalogueRefs,
                dependencyRefs,
                tupleRefs,
                uiRefs,
                provenanceRef,
                null,
                null);
    }

    private static PackageFacts validFacts() {
        return facts(
                List.of(ALPHA),
                List.of(ALPHA + "@0.1.0"),
                List.of(TUPLE.ref()),
                List.of("platform.inventory"),
                "runtime",
                PROVENANCE);
    }

    @Test
    void acceptsAStructurallyValidAndConsistentPackage() {
        CapabilityRegistry registry = registry(descriptors("alpha.json", record(ALPHA, "0.1.0", "{}", "Runtime")));
        PackageValidationResult result = VALIDATOR.validate(validFacts(), registry, modules(), List.of(TUPLE));
        assertEquals(PACKAGE, result.packageId());
        assertEquals("PASS", result.outcome());
        assertTrue(result.accepted());
        assertTrue(result.codes().isEmpty());
        assertEquals(result, VALIDATOR.validate(validFacts(), registry, modules(), List.of(TUPLE)));
    }

    @Test
    void rejectsUnknownManifestCatalogueDependencyTupleProvenanceAndUiReferences() {
        CapabilityRegistry registry = registry(descriptors("alpha.json", record(ALPHA, "0.1.0", "{}", "Runtime")));
        PackageFacts facts = facts(
                List.of("authority.f01.platform.runtime.absent"),
                List.of("authority.f01.platform.runtime.ledger@0.1.0"),
                List.of("authority.f01.platform.runtime.alpha@9.9.9/1.0.0/0.1.0/0.1.0/0.1.0/none"),
                List.of("platform.absent"),
                "absent",
                "");
        PackageValidationResult result = VALIDATOR.validate(facts, registry, modules(), List.of(TUPLE));
        assertEquals("REJECT", result.outcome());
        assertFalse(result.accepted());
        assertEquals(
                List.of(
                        "CAPABILITY_UNKNOWN",
                        "CATALOGUE_RECORD_UNKNOWN",
                        "COMPATIBILITY_TUPLE_UNKNOWN",
                        "MANIFEST_REF_MISSING",
                        "PROVENANCE_MISSING",
                        "UI_CONTRIBUTION_UNKNOWN"),
                result.codes());
    }

    @Test
    void reportsAmbiguityContractMismatchAndResolverDiagnostics() {
        String dependency = "{\"dependency\": {\"requiredCapabilities\": [{\"id\": \""
                + "authority.f01.platform.runtime.absent"
                + "\", \"version\": \"0.1.0\"}]}}";
        CapabilityRegistry registry = registry(descriptors(
                "alpha.json", record(ALPHA, "0.1.0", "{}", "Runtime"),
                "beta.json", record(BETA, "0.1.0", dependency, "Runtime"),
                "delta-sales.json", record(DELTA, "0.1.0", "{}", "Sales"),
                "delta-finance.json", record(DELTA, "0.1.0", "{}", "Finance")));
        PackageFacts facts = facts(
                List.of(ALPHA, BETA, DELTA), List.of(ALPHA + "@0.2.0"), List.of(), List.of(), "runtime", PROVENANCE);
        PackageValidationResult result = VALIDATOR.validate(facts, registry, modules(), List.of());
        assertEquals("REJECT", result.outcome());
        assertEquals(
                List.of("CAPABILITY_AMBIGUOUS", "CONTRACT_INCOMPATIBLE", "DEPENDENCY_UNSATISFIED"), result.codes());
    }

    @Test
    void rejectsProhibitedContentAndOversizedReferences() {
        CapabilityRegistry registry = registry(descriptors("alpha.json", record(ALPHA, "0.1.0", "{}", "Runtime")));
        PackageValidationResult prohibited = VALIDATOR.validate(
                facts(List.of(ALPHA), List.of(), List.of(), List.of(), "runtime", "release:<script"),
                registry,
                modules(),
                List.of());
        assertEquals("REJECT", prohibited.outcome());
        assertEquals(List.of("INVALID_RECORD", "UNSUPPORTED_PACKAGE_CONTENT"), prohibited.codes());

        PackageValidationResult oversized = VALIDATOR.validate(
                facts(List.of(ALPHA), List.of(), List.of(), List.of("x".repeat(300)), "runtime", PROVENANCE),
                registry,
                modules(),
                List.of());
        assertEquals("REJECT", oversized.outcome());
        assertEquals(List.of("INVALID_RECORD", "SIZE_LIMIT_EXCEEDED"), oversized.codes());
    }

    @Test
    void enforcesClaimedOutcomeAndCodeListConsistency() {
        CapabilityRegistry registry = registry(descriptors("alpha.json", record(ALPHA, "0.1.0", "{}", "Runtime")));
        PackageFacts passWithCodes = new PackageFacts(
                PACKAGE,
                "0.1.0",
                "runtime",
                List.of(ALPHA),
                List.of(),
                List.of(),
                List.of(),
                PROVENANCE,
                "PASS",
                List.of("DEPENDENCY_UNSATISFIED"));
        PackageValidationResult conflict = VALIDATOR.validate(passWithCodes, registry, modules(), List.of());
        assertEquals("REJECT", conflict.outcome());
        assertEquals(List.of("OUTCOME_CODE_CONFLICT"), conflict.codes());

        PackageFacts rejectWithoutCodes = new PackageFacts(
                PACKAGE,
                "0.1.0",
                "runtime",
                List.of(ALPHA),
                List.of(),
                List.of(),
                List.of(),
                PROVENANCE,
                "REJECT",
                List.of());
        PackageValidationResult missing = VALIDATOR.validate(rejectWithoutCodes, registry, modules(), List.of());
        assertEquals("REJECT", missing.outcome());
        assertEquals(List.of("CODE_REQUIRED"), missing.codes());

        PackageFacts rejectWithCodes = new PackageFacts(
                PACKAGE,
                "0.1.0",
                "runtime",
                List.of(ALPHA),
                List.of(),
                List.of(),
                List.of(),
                PROVENANCE,
                "REJECT",
                List.of("DEPENDENCY_UNSATISFIED"));
        PackageValidationResult claimed = VALIDATOR.validate(rejectWithCodes, registry, modules(), List.of());
        assertEquals("REJECT", claimed.outcome());
        assertEquals(List.of("DEPENDENCY_UNSATISFIED"), claimed.codes());

        PackageFacts codesWithoutOutcome = new PackageFacts(
                PACKAGE,
                "0.1.0",
                "runtime",
                List.of(ALPHA),
                List.of(),
                List.of(),
                List.of(),
                PROVENANCE,
                null,
                List.of("DEPENDENCY_UNSATISFIED"));
        assertEquals(
                List.of("INVALID_RECORD"),
                VALIDATOR
                        .validate(codesWithoutOutcome, registry, modules(), List.of())
                        .codes());
    }

    @Test
    void failsClosedWhenFactsOrInputsAreUnavailableOrMalformed() {
        CapabilityRegistry registry = registry(descriptors("alpha.json", record(ALPHA, "0.1.0", "{}", "Runtime")));
        PackageValidationResult nullFacts = VALIDATOR.validate(null, registry, modules(), List.of());
        assertEquals("REJECT", nullFacts.outcome());
        assertNull(nullFacts.packageId());
        assertEquals(List.of("INVALID_RECORD"), nullFacts.codes());

        PackageFacts nullList = new PackageFacts(
                PACKAGE, "0.1.0", "runtime", null, List.of(), List.of(), List.of(), PROVENANCE, null, null);
        assertEquals(
                List.of("INVALID_RECORD"),
                VALIDATOR.validate(nullList, registry, modules(), List.of()).codes());

        CapabilityRegistry unavailableRegistry = CapabilityRegistry.unavailable("OVERSIZED");
        PackageValidationResult noRegistry =
                VALIDATOR.validate(validFacts(), unavailableRegistry, modules(), List.of(TUPLE));
        assertEquals(List.of("OVERSIZED"), noRegistry.codes());
        assertEquals("REJECT", noRegistry.outcome());

        PackageValidationResult noModules =
                VALIDATOR.validate(validFacts(), registry, ModuleCatalogue.unavailable("OVERSIZED"), List.of(TUPLE));
        assertEquals(List.of("MODULE_CATALOGUE_UNAVAILABLE"), noModules.codes());
        assertEquals("REJECT", noModules.outcome());
    }

    @Test
    void boundsDeclaredIdsVersionsClaimedCodesAndTuplesWithoutThrowing() {
        CapabilityRegistry registry = registry(descriptors("alpha.json", record(ALPHA, "0.1.0", "{}", "Runtime")));

        PackageFacts prohibitedCode = new PackageFacts(
                PACKAGE,
                "0.1.0",
                "runtime",
                List.of(ALPHA),
                List.of(),
                List.of(),
                List.of(),
                PROVENANCE,
                "REJECT",
                List.of("password=hunter2"));
        PackageValidationResult prohibitedClaim = VALIDATOR.validate(prohibitedCode, registry, modules(), List.of());
        assertEquals("REJECT", prohibitedClaim.outcome());
        assertEquals(List.of("INVALID_RECORD", "UNSUPPORTED_PACKAGE_CONTENT"), prohibitedClaim.codes());

        PackageFacts lowerCaseCode = new PackageFacts(
                PACKAGE,
                "0.1.0",
                "runtime",
                List.of(ALPHA),
                List.of(),
                List.of(),
                List.of(),
                PROVENANCE,
                "REJECT",
                List.of("not-a-code"));
        assertEquals(
                List.of("INVALID_RECORD"),
                VALIDATOR
                        .validate(lowerCaseCode, registry, modules(), List.of())
                        .codes());

        PackageFacts prohibitedPackage = new PackageFacts(
                "token=abc",
                "0.1.0",
                "runtime",
                List.of(ALPHA),
                List.of(),
                List.of(),
                List.of(),
                PROVENANCE,
                null,
                null);
        PackageValidationResult badPackage = VALIDATOR.validate(prohibitedPackage, registry, modules(), List.of());
        assertNull(badPackage.packageId());
        assertEquals(List.of("INVALID_RECORD", "UNSUPPORTED_PACKAGE_CONTENT"), badPackage.codes());

        PackageFacts leadingZeroVersion = new PackageFacts(
                PACKAGE, "01.0.0", "runtime", List.of(ALPHA), List.of(), List.of(), List.of(), PROVENANCE, null, null);
        assertEquals(
                List.of("INVALID_RECORD"),
                VALIDATOR
                        .validate(leadingZeroVersion, registry, modules(), List.of())
                        .codes());

        PackageFacts nullDependency =
                facts(List.of(ALPHA), Arrays.asList((String) null), List.of(), List.of(), "runtime", PROVENANCE);
        assertEquals(
                List.of("INVALID_RECORD", "SIZE_LIMIT_EXCEEDED"),
                VALIDATOR
                        .validate(nullDependency, registry, modules(), List.of())
                        .codes());

        PackageFacts tupleRef =
                facts(List.of(ALPHA), List.of(), List.of(TUPLE.ref()), List.of(), "runtime", PROVENANCE);
        assertEquals(
                List.of("COMPATIBILITY_TUPLE_UNKNOWN", "INVALID_RECORD"),
                VALIDATOR
                        .validate(tupleRef, registry, modules(), Arrays.asList((TupleFact) null))
                        .codes());
        TupleFact leadingZeroContract = new TupleFact(
                "0.1.0",
                ALPHA,
                "01.0.0",
                "1.0.0",
                "0.1.0",
                "0.1.0",
                "0.1.0",
                null,
                "compatible",
                List.of("evidence:release/2026-12-18"),
                "2026-12-18");
        assertEquals(
                List.of("COMPATIBILITY_TUPLE_UNKNOWN", "INVALID_RECORD"),
                VALIDATOR
                        .validate(tupleRef, registry, modules(), List.of(leadingZeroContract))
                        .codes());
    }

    @Test
    void rejectsOversizedReferenceListsWithTheSizeCodeAlone() {
        CapabilityRegistry registry = registry(descriptors("alpha.json", record(ALPHA, "0.1.0", "{}", "Runtime")));
        PackageFacts oversized =
                facts(Collections.nCopies(257, ALPHA), List.of(), List.of(), List.of(), "runtime", PROVENANCE);
        PackageValidationResult result = VALIDATOR.validate(oversized, registry, modules(), List.of());
        assertEquals(PACKAGE, result.packageId());
        assertEquals("REJECT", result.outcome());
        assertEquals(List.of("SIZE_LIMIT_EXCEEDED"), result.codes());
    }
}
