package com.authoritypro.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.ConfigurationBoundary;
import com.authoritypro.platform.runtime.application.ConfigurationCatalogue;
import com.authoritypro.platform.runtime.application.ConfigurationResolution;
import com.authoritypro.platform.runtime.application.ConfigurationResolution.Source;
import com.authoritypro.platform.runtime.application.RuntimeDeploymentSettings;
import com.authoritypro.platform.runtime.domain.ConfigurationConstraints;
import com.authoritypro.platform.runtime.domain.ConfigurationContext;
import com.authoritypro.platform.runtime.domain.ConfigurationDefinition;
import com.authoritypro.platform.runtime.domain.ConfigurationException;
import com.authoritypro.platform.runtime.domain.ConfigurationException.Code;
import com.authoritypro.platform.runtime.domain.ConfigurationMutability;
import com.authoritypro.platform.runtime.domain.ConfigurationScope;
import com.authoritypro.platform.runtime.domain.ConfigurationSensitivity;
import com.authoritypro.platform.runtime.domain.ConfigurationValueType;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class ConfigurationEngineTest {
    private static final UUID TENANT = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID COMPANY = UUID.fromString("30000000-0000-4000-8000-000000000002");
    private static final UUID ACTOR = UUID.fromString("30000000-0000-4000-8000-000000000003");
    private static final UUID REQUEST = UUID.fromString("30000000-0000-4000-8000-000000000004");
    private static final String READ = RuntimeDeploymentSettings.READ_PERMISSION;
    private static final String WRITE = RuntimeDeploymentSettings.WRITE_PERMISSION;

    @Test
    void definitionsAndConstraintsValidateStableDeclarations() {
        ConfigurationDefinition locale = definition(
                "runtime.log.level",
                ConfigurationValueType.ENUM,
                null,
                false,
                ConfigurationConstraints.enumeration(Set.of("off", "basic", "detailed")),
                "basic");
        assertEquals("basic", locale.validateValue("basic"));
        assertEquals("off", locale.validateValue("off"));
        assertConfigurationError(Code.INVALID_VALUE, () -> locale.validateValue("verbose"));
        assertConfigurationError(Code.INVALID_VALUE, () -> locale.validateValue(null));
        assertFalse(locale.required());
        assertFalse(locale.secret());

        ConfigurationDefinition bounded = definition(
                "runtime.diagnostics.limit",
                ConfigurationValueType.INTEGER,
                null,
                false,
                ConfigurationConstraints.integer(0, 2048),
                "1024");
        assertEquals("2048", bounded.validateValue("2048"));
        assertEquals("0", bounded.validateValue("0"));
        assertConfigurationError(Code.INVALID_VALUE, () -> bounded.validateValue("-1"));
        assertConfigurationError(Code.INVALID_VALUE, () -> bounded.validateValue("2049"));

        ConfigurationDefinition flag = definition(
                "runtime.diagnostics.enabled",
                ConfigurationValueType.BOOLEAN,
                null,
                true,
                ConfigurationConstraints.booleanValue(),
                null);
        assertTrue(flag.required());
        assertEquals("true", flag.validateValue("true"));
        assertConfigurationError(Code.INVALID_VALUE, () -> flag.validateValue("TRUE"));

        ConfigurationDefinition pattern = definition(
                "runtime.diagnostics.label",
                ConfigurationValueType.STRING,
                null,
                false,
                ConfigurationConstraints.string(1, 8, "[a-z]{1,8}"),
                "label");
        assertEquals("abc", pattern.validateValue("abc"));
        assertConfigurationError(Code.INVALID_VALUE, () -> pattern.validateValue("toolonglabel"));
        assertConfigurationError(Code.INVALID_VALUE, () -> pattern.validateValue("ABC"));

        ConfigurationDefinition overriding = new ConfigurationDefinition(
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.STRING,
                Set.of(ConfigurationScope.DEPLOYMENT, ConfigurationScope.TENANT),
                Set.of(ConfigurationScope.TENANT),
                null,
                true,
                ConfigurationSensitivity.PUBLIC_SAFE,
                ConfigurationMutability.RESTART_REQUIRED,
                READ,
                WRITE,
                2,
                ConfigurationConstraints.string(1, 16));
        assertEquals(Set.of(ConfigurationScope.DEPLOYMENT, ConfigurationScope.TENANT), overriding.allowedScopes());
        assertEquals(Set.of(ConfigurationScope.TENANT), overriding.overrideScopes());
        assertEquals(2, overriding.definitionVersion());

        rejectDefinition(
                Code.INVALID_DEFINITION,
                "nodot",
                "runtime",
                ConfigurationValueType.STRING,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "value",
                false,
                ConfigurationConstraints.string(1, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "Runtime.Bad",
                "runtime",
                ConfigurationValueType.STRING,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "value",
                false,
                ConfigurationConstraints.string(1, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "Bad Owner",
                ConfigurationValueType.STRING,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "value",
                false,
                ConfigurationConstraints.string(1, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                null,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                null,
                true,
                ConfigurationConstraints.string(1, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.STRING,
                Set.of(),
                Set.of(),
                "value",
                false,
                ConfigurationConstraints.string(1, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.STRING,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(ConfigurationScope.TENANT),
                "value",
                false,
                ConfigurationConstraints.string(1, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.STRING,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(ConfigurationScope.DEPLOYMENT),
                "value",
                false,
                ConfigurationConstraints.string(1, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.STRING,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "value",
                true,
                ConfigurationConstraints.string(1, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.STRING,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                null,
                false,
                ConfigurationConstraints.string(1, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.BOOLEAN,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "true",
                false,
                ConfigurationConstraints.integer(0, 1));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.INTEGER,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "1",
                false,
                ConfigurationConstraints.string(1, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.ENUM,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "basic",
                false,
                ConfigurationConstraints.string(1, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.STRING,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "value",
                false,
                ConfigurationConstraints.integer(0, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.BOOLEAN,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "maybe",
                false,
                ConfigurationConstraints.booleanValue());
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.INTEGER,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "9",
                false,
                ConfigurationConstraints.integer(0, 8));
        rejectDefinition(
                Code.INVALID_DEFINITION,
                "runtime.diagnostics.mode",
                "runtime",
                ConfigurationValueType.ENUM,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "unknown",
                false,
                ConfigurationConstraints.enumeration(Set.of("basic")));
        assertConfigurationError(Code.INVALID_DEFINITION, () -> ConfigurationConstraints.integer(2, 1));
        assertConfigurationError(Code.INVALID_DEFINITION, () -> ConfigurationConstraints.string(-1, 8));
        assertConfigurationError(Code.INVALID_DEFINITION, () -> ConfigurationConstraints.string(1, 0));
        assertConfigurationError(Code.INVALID_DEFINITION, () -> ConfigurationConstraints.string(9, 8));
        assertConfigurationError(Code.INVALID_DEFINITION, () -> ConfigurationConstraints.string(1, 8, " "));
        assertConfigurationError(Code.INVALID_DEFINITION, () -> ConfigurationConstraints.string(1, 8, "["));
        assertConfigurationError(Code.INVALID_DEFINITION, () -> ConfigurationConstraints.enumeration(Set.of()));
        assertConfigurationError(
                Code.INVALID_DEFINITION, () -> ConfigurationConstraints.enumeration(Set.of("Bad Value")));
        assertConfigurationError(
                Code.INVALID_DEFINITION, () -> new ConfigurationConstraints(5L, 1L, null, null, null, Set.of()));
        assertConfigurationError(
                Code.INVALID_DEFINITION, () -> new ConfigurationConstraints(null, null, 2, null, null, null));
    }

    @Test
    void contextFailsClosedAndRequiresServerVerifiedScopeActorMembership() {
        Set<String> input = new HashSet<>(Set.of(READ));
        ConfigurationContext context = ConfigurationContext.deployment(ACTOR, input, REQUEST);
        input.add("extra.permission");
        assertEquals(ConfigurationScope.DEPLOYMENT, context.scope());
        assertEquals(ACTOR, context.actorId());
        assertTrue(context.membershipVerified());
        assertEquals(Set.of(READ), context.permissions());
        assertEquals(REQUEST, context.requestId());
        assertThrows(
                UnsupportedOperationException.class, () -> context.permissions().add("another.permission"));
        context.requirePermission(READ);
        assertConfigurationError(Code.PERMISSION_DENIED, () -> context.requirePermission("audit.read.tenant"));
        assertConfigurationError(Code.INVALID_DEFINITION, () -> context.requirePermission(null));
        assertConfigurationError(Code.INVALID_DEFINITION, () -> context.requirePermission("Bad Permission"));

        ConfigurationContext tenant =
                new ConfigurationContext(ConfigurationScope.TENANT, TENANT, null, ACTOR, true, Set.of(READ), REQUEST);
        assertEquals(TENANT, tenant.tenantId());
        ConfigurationContext company = new ConfigurationContext(
                ConfigurationScope.COMPANY, TENANT, COMPANY, ACTOR, true, Set.of(READ), REQUEST);
        assertEquals(COMPANY, company.companyId());

        assertConfigurationError(
                Code.SCOPE_MISSING,
                () -> new ConfigurationContext(null, null, null, ACTOR, true, Set.of(READ), REQUEST));
        assertConfigurationError(
                Code.INVALID_SCOPE,
                () -> new ConfigurationContext(
                        ConfigurationScope.DEPLOYMENT, TENANT, null, ACTOR, true, Set.of(READ), REQUEST));
        assertConfigurationError(
                Code.INVALID_SCOPE,
                () -> new ConfigurationContext(
                        ConfigurationScope.TENANT, null, null, ACTOR, true, Set.of(READ), REQUEST));
        assertConfigurationError(
                Code.INVALID_SCOPE,
                () -> new ConfigurationContext(
                        ConfigurationScope.TENANT, TENANT, COMPANY, ACTOR, true, Set.of(READ), REQUEST));
        assertConfigurationError(
                Code.INVALID_SCOPE,
                () -> new ConfigurationContext(
                        ConfigurationScope.COMPANY, TENANT, null, ACTOR, true, Set.of(READ), REQUEST));
        assertConfigurationError(
                Code.ACTOR_MISSING,
                () -> new ConfigurationContext(
                        ConfigurationScope.DEPLOYMENT, null, null, null, true, Set.of(READ), REQUEST));
        assertConfigurationError(
                Code.MEMBERSHIP_MISSING,
                () -> new ConfigurationContext(
                        ConfigurationScope.DEPLOYMENT, null, null, ACTOR, false, Set.of(READ), REQUEST));
        assertConfigurationError(
                Code.INVALID_DEFINITION,
                () -> new ConfigurationContext(ConfigurationScope.DEPLOYMENT, null, null, ACTOR, true, null, REQUEST));
        assertConfigurationError(
                Code.INVALID_DEFINITION,
                () -> new ConfigurationContext(
                        ConfigurationScope.DEPLOYMENT, null, null, ACTOR, true, Set.of("Bad Permission"), REQUEST));
        assertConfigurationError(
                Code.REQUEST_ID_MISSING,
                () -> new ConfigurationContext(
                        ConfigurationScope.DEPLOYMENT, null, null, ACTOR, true, Set.of(READ), null));
    }

    @Test
    void runtimeDeploymentCatalogueDeclaresOwnedNonSecretDeploymentKeys() {
        ConfigurationCatalogue catalogue = RuntimeDeploymentSettings.catalogue();
        assertEquals(4, catalogue.size());
        assertEquals(Set.of(RuntimeDeploymentSettings.OWNER), catalogue.declaredOwners());
        assertEquals(
                Set.of(
                        RuntimeDeploymentSettings.HSTS_MAX_AGE,
                        RuntimeDeploymentSettings.SESSION_COOKIE_NAME,
                        RuntimeDeploymentSettings.SESSION_SECURE,
                        RuntimeDeploymentSettings.WORKER_ID),
                catalogue.keys());
        assertThrows(UnsupportedOperationException.class, () -> catalogue.keys().add("runtime.extra.key"));
        for (String key : catalogue.keys()) {
            ConfigurationDefinition definition = catalogue.require(key);
            assertEquals(RuntimeDeploymentSettings.OWNER, definition.owner());
            assertEquals(Set.of(ConfigurationScope.DEPLOYMENT), definition.allowedScopes());
            assertEquals(Set.of(), definition.overrideScopes());
            assertFalse(definition.secret());
            assertEquals(READ, definition.readPermission());
            assertEquals(WRITE, definition.writePermission());
            assertEquals(1, definition.definitionVersion());
            assertEquals(ConfigurationMutability.RESTART_REQUIRED, definition.mutability());
        }
        assertEquals(
                "authority-pro-local",
                catalogue.require(RuntimeDeploymentSettings.WORKER_ID).defaultValue());
        assertEquals(
                ConfigurationValueType.INTEGER,
                catalogue.require(RuntimeDeploymentSettings.HSTS_MAX_AGE).type());

        ConfigurationContext context = ConfigurationContext.deployment(ACTOR, Set.of(READ), REQUEST);
        Map<String, String> deployment = new LinkedHashMapBuilder()
                .put(RuntimeDeploymentSettings.HSTS_MAX_AGE, "15768000")
                .put(RuntimeDeploymentSettings.SESSION_COOKIE_NAME, "__Host-authority_pro_session")
                .put(RuntimeDeploymentSettings.SESSION_SECURE, "true")
                .put("authority.unknown.key", "ignored-by-this-read")
                .build();
        Map<String, String> before = Map.copyOf(deployment);

        ConfigurationResolution hsts =
                ConfigurationBoundary.read(context, RuntimeDeploymentSettings.HSTS_MAX_AGE, catalogue, deployment);
        assertEquals(
                new ConfigurationResolution(
                        RuntimeDeploymentSettings.HSTS_MAX_AGE,
                        "15768000",
                        ConfigurationValueType.INTEGER,
                        Source.DEPLOYMENT_OVERRIDE,
                        1,
                        ConfigurationMutability.RESTART_REQUIRED),
                hsts);
        ConfigurationResolution worker =
                ConfigurationBoundary.read(context, RuntimeDeploymentSettings.WORKER_ID, catalogue, deployment);
        assertEquals(
                new ConfigurationResolution(
                        RuntimeDeploymentSettings.WORKER_ID,
                        "authority-pro-local",
                        ConfigurationValueType.STRING,
                        Source.DEFAULT,
                        1,
                        ConfigurationMutability.RESTART_REQUIRED),
                worker);
        assertEquals(before, deployment);

        Map<String, String> overridden = new LinkedHashMapBuilder()
                .putAll(before)
                .put(RuntimeDeploymentSettings.WORKER_ID, "authority-pro-staging-1")
                .build();
        ConfigurationResolution workerOverride =
                ConfigurationBoundary.read(context, RuntimeDeploymentSettings.WORKER_ID, catalogue, overridden);
        assertEquals("authority-pro-staging-1", workerOverride.value());
        assertEquals(Source.DEPLOYMENT_OVERRIDE, workerOverride.source());

        for (String requiredKey : List.of(
                RuntimeDeploymentSettings.HSTS_MAX_AGE,
                RuntimeDeploymentSettings.SESSION_COOKIE_NAME,
                RuntimeDeploymentSettings.SESSION_SECURE)) {
            assertConfigurationError(
                    Code.MISSING_VALUE, () -> ConfigurationBoundary.read(context, requiredKey, catalogue, Map.of()));
        }
        assertConfigurationError(
                Code.UNKNOWN_KEY,
                () -> ConfigurationBoundary.read(context, "runtime.missing.key", catalogue, deployment));
        assertConfigurationError(
                Code.INVALID_DEFINITION, () -> ConfigurationBoundary.read(context, "Bad Key", catalogue, deployment));
        assertConfigurationError(
                Code.INVALID_DEFINITION, () -> ConfigurationBoundary.read(context, null, catalogue, deployment));
    }

    @Test
    void boundaryRejectsTenantScopeSecretAndMissingPermissionBeforeResolution() {
        ConfigurationDefinition tenantOnly = new ConfigurationDefinition(
                "platform.ui.default-locale",
                "tenancy",
                ConfigurationValueType.ENUM,
                Set.of(ConfigurationScope.TENANT),
                Set.of(),
                "en",
                false,
                ConfigurationSensitivity.INTERNAL,
                ConfigurationMutability.RESTART_REQUIRED,
                "tenancy.configuration.read",
                "tenancy.configuration.write",
                1,
                ConfigurationConstraints.enumeration(Set.of("en", "fr", "it", "ar")));
        ConfigurationDefinition secret = new ConfigurationDefinition(
                "runtime.bootstrap.password",
                "runtime",
                ConfigurationValueType.STRING,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                null,
                true,
                ConfigurationSensitivity.SECRET_REFERENCE,
                ConfigurationMutability.RESTART_REQUIRED,
                READ,
                WRITE,
                1,
                ConfigurationConstraints.string(1, 64));
        ConfigurationDefinition sensitive = new ConfigurationDefinition(
                "runtime.internal.token",
                "runtime",
                ConfigurationValueType.STRING,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                "sensitive-default",
                false,
                ConfigurationSensitivity.SENSITIVE,
                ConfigurationMutability.RESTART_REQUIRED,
                READ,
                WRITE,
                1,
                ConfigurationConstraints.string(1, 64));
        ConfigurationCatalogue catalogue =
                ConfigurationCatalogue.of(Set.of("runtime", "tenancy"), List.of(tenantOnly, secret, sensitive));
        ConfigurationContext deployment = ConfigurationContext.deployment(ACTOR, Set.of(READ), REQUEST);
        ConfigurationContext tenant = new ConfigurationContext(
                ConfigurationScope.TENANT, TENANT, null, ACTOR, true, Set.of("tenancy.configuration.read"), REQUEST);

        assertConfigurationError(
                Code.SCOPE_DENIED,
                () -> ConfigurationBoundary.read(deployment, "platform.ui.default-locale", catalogue, Map.of()));
        assertConfigurationError(
                Code.SCOPE_DENIED,
                () -> ConfigurationBoundary.read(tenant, "platform.ui.default-locale", catalogue, Map.of()));

        Map<String, String> withSecret = Map.of("runtime.bootstrap.password", "super-secret-value");
        ConfigurationException secretFailure = assertThrows(
                ConfigurationException.class,
                () -> ConfigurationBoundary.read(deployment, "runtime.bootstrap.password", catalogue, withSecret));
        assertEquals(Code.SECRET_VALUE_FORBIDDEN, secretFailure.code());
        assertEquals("SECRET_VALUE_FORBIDDEN", secretFailure.getMessage());
        assertFalse(secretFailure.getMessage().contains("super-secret-value"));
        assertConfigurationError(
                Code.SECRET_VALUE_FORBIDDEN,
                () -> ConfigurationBoundary.read(deployment, "runtime.internal.token", catalogue, Map.of()));

        ConfigurationContext unpermitted = ConfigurationContext.deployment(ACTOR, Set.of("other.permission"), REQUEST);
        ConfigurationCatalogue runtime = RuntimeDeploymentSettings.catalogue();
        assertConfigurationError(
                Code.PERMISSION_DENIED,
                () -> ConfigurationBoundary.read(unpermitted, RuntimeDeploymentSettings.WORKER_ID, runtime, Map.of()));

        assertConfigurationError(
                Code.SCOPE_MISSING,
                () -> ConfigurationBoundary.read(null, RuntimeDeploymentSettings.WORKER_ID, runtime, Map.of()));
        assertConfigurationError(
                Code.INVALID_DEFINITION,
                () -> ConfigurationBoundary.read(deployment, RuntimeDeploymentSettings.WORKER_ID, null, Map.of()));
        assertConfigurationError(
                Code.INVALID_DEFINITION,
                () -> ConfigurationBoundary.read(deployment, RuntimeDeploymentSettings.WORKER_ID, runtime, null));

        assertConfigurationError(
                Code.UNDECLARED_OWNER, () -> ConfigurationCatalogue.of(Set.of("runtime"), List.of(tenantOnly)));
        assertConfigurationError(
                Code.DUPLICATE_DEFINITION,
                () -> ConfigurationCatalogue.of(
                        Set.of("runtime"),
                        List.of(
                                definition(
                                        RuntimeDeploymentSettings.WORKER_ID,
                                        ConfigurationValueType.STRING,
                                        null,
                                        false,
                                        ConfigurationConstraints.string(1, 128),
                                        "authority-pro-local"),
                                definition(
                                        RuntimeDeploymentSettings.WORKER_ID,
                                        ConfigurationValueType.STRING,
                                        null,
                                        false,
                                        ConfigurationConstraints.string(1, 128),
                                        "authority-pro-other"))));
        assertConfigurationError(
                Code.INVALID_DEFINITION,
                () -> ConfigurationCatalogue.of(
                        Set.of("runtime"), java.util.Arrays.asList((ConfigurationDefinition) null)));
        assertConfigurationError(Code.INVALID_DEFINITION, () -> ConfigurationCatalogue.of(null, List.of()));
        assertConfigurationError(Code.INVALID_DEFINITION, () -> ConfigurationCatalogue.of(Set.of("runtime"), null));
        assertConfigurationError(
                Code.INVALID_DEFINITION, () -> ConfigurationCatalogue.of(Set.of("Bad Owner"), List.of()));
    }

    @Test
    void invalidOverrideValuesFailClosedForEveryType() {
        ConfigurationCatalogue catalogue = RuntimeDeploymentSettings.catalogue();
        ConfigurationContext context = ConfigurationContext.deployment(ACTOR, Set.of(READ), REQUEST);

        for (String invalid : List.of("-1", "063", "1e3", "63072001", "abc", " ", "")) {
            assertConfigurationError(
                    Code.INVALID_VALUE,
                    () -> ConfigurationBoundary.read(
                            context,
                            RuntimeDeploymentSettings.HSTS_MAX_AGE,
                            catalogue,
                            Map.of(RuntimeDeploymentSettings.HSTS_MAX_AGE, invalid)));
        }
        for (String invalid : List.of("-1", "TRUE", "1", "yes", "")) {
            assertConfigurationError(
                    Code.INVALID_VALUE,
                    () -> ConfigurationBoundary.read(
                            context,
                            RuntimeDeploymentSettings.SESSION_SECURE,
                            catalogue,
                            Map.of(RuntimeDeploymentSettings.SESSION_SECURE, invalid)));
        }
        for (String invalid : List.of("", " ", "bad name", "x".repeat(65))) {
            assertConfigurationError(
                    Code.INVALID_VALUE,
                    () -> ConfigurationBoundary.read(
                            context,
                            RuntimeDeploymentSettings.SESSION_COOKIE_NAME,
                            catalogue,
                            Map.of(RuntimeDeploymentSettings.SESSION_COOKIE_NAME, invalid)));
        }
        ConfigurationDefinition locale = definition(
                "runtime.log.level",
                ConfigurationValueType.ENUM,
                null,
                false,
                ConfigurationConstraints.enumeration(Set.of("off", "basic")),
                "basic");
        ConfigurationCatalogue enumCatalogue = ConfigurationCatalogue.of(Set.of("runtime"), List.of(locale));
        assertConfigurationError(
                Code.INVALID_VALUE,
                () -> ConfigurationBoundary.read(
                        context, "runtime.log.level", enumCatalogue, Map.of("runtime.log.level", "verbose")));
        assertEquals(
                "off",
                ConfigurationBoundary.read(
                                context, "runtime.log.level", enumCatalogue, Map.of("runtime.log.level", "off"))
                        .value());

        Map<String, String> nullOverride = new HashMap<>();
        nullOverride.put(RuntimeDeploymentSettings.SESSION_SECURE, null);
        assertConfigurationError(
                Code.INVALID_VALUE,
                () -> ConfigurationBoundary.read(
                        context, RuntimeDeploymentSettings.SESSION_SECURE, catalogue, nullOverride));
        ConfigurationResolution maximum = ConfigurationBoundary.read(
                context,
                RuntimeDeploymentSettings.HSTS_MAX_AGE,
                catalogue,
                Map.of(RuntimeDeploymentSettings.HSTS_MAX_AGE, "63072000"));
        assertEquals("63072000", maximum.value());
        ConfigurationResolution minimum = ConfigurationBoundary.read(
                context,
                RuntimeDeploymentSettings.HSTS_MAX_AGE,
                catalogue,
                Map.of(RuntimeDeploymentSettings.HSTS_MAX_AGE, "0"));
        assertEquals("0", minimum.value());
        assertEquals(
                "false",
                ConfigurationBoundary.read(
                                context,
                                RuntimeDeploymentSettings.SESSION_SECURE,
                                catalogue,
                                Map.of(RuntimeDeploymentSettings.SESSION_SECURE, "false"))
                        .value());
    }

    @Test
    void resolutionIsDeterministicSideEffectFreeAndExplainsProvenance() {
        ConfigurationCatalogue catalogue = RuntimeDeploymentSettings.catalogue();
        ConfigurationContext context = ConfigurationContext.deployment(ACTOR, Set.of(READ), REQUEST);
        Map<String, String> deployment = new LinkedHashMapBuilder()
                .put(RuntimeDeploymentSettings.SESSION_COOKIE_NAME, "__Host-authority_pro_session")
                .put(RuntimeDeploymentSettings.WORKER_ID, "authority-pro-staging-1")
                .build();
        Map<String, String> snapshot = Map.copyOf(deployment);
        int size = catalogue.size();

        ConfigurationResolution first =
                ConfigurationBoundary.read(context, RuntimeDeploymentSettings.WORKER_ID, catalogue, deployment);
        ConfigurationResolution second =
                ConfigurationBoundary.read(context, RuntimeDeploymentSettings.WORKER_ID, catalogue, deployment);
        assertEquals(first, second);
        assertEquals("authority-pro-staging-1", first.value());
        assertEquals(Source.DEPLOYMENT_OVERRIDE, first.source());
        assertEquals(ConfigurationMutability.RESTART_REQUIRED, first.mutability());
        assertEquals(1, first.definitionVersion());
        assertEquals(snapshot, deployment);
        assertEquals(size, catalogue.size());

        ConfigurationResolution defaultResolution =
                ConfigurationBoundary.read(context, RuntimeDeploymentSettings.WORKER_ID, catalogue, Map.of());
        assertEquals(Source.DEFAULT, defaultResolution.source());
        assertEquals("authority-pro-local", defaultResolution.value());

        assertConfigurationError(
                Code.INVALID_DEFINITION,
                () -> new ConfigurationResolution(
                        "Bad Key",
                        "value",
                        ConfigurationValueType.STRING,
                        Source.DEFAULT,
                        1,
                        ConfigurationMutability.RESTART_REQUIRED));
        assertConfigurationError(
                Code.INVALID_DEFINITION,
                () -> new ConfigurationResolution(
                        "runtime.worker.id",
                        null,
                        ConfigurationValueType.STRING,
                        Source.DEFAULT,
                        1,
                        ConfigurationMutability.RESTART_REQUIRED));
        assertConfigurationError(
                Code.INVALID_DEFINITION,
                () -> new ConfigurationResolution(
                        "runtime.worker.id",
                        "value",
                        null,
                        Source.DEFAULT,
                        1,
                        ConfigurationMutability.RESTART_REQUIRED));
        assertConfigurationError(
                Code.INVALID_DEFINITION,
                () -> new ConfigurationResolution(
                        "runtime.worker.id",
                        "value",
                        ConfigurationValueType.STRING,
                        null,
                        1,
                        ConfigurationMutability.RESTART_REQUIRED));
        assertConfigurationError(
                Code.INVALID_DEFINITION,
                () -> new ConfigurationResolution(
                        "runtime.worker.id",
                        "value",
                        ConfigurationValueType.STRING,
                        Source.DEFAULT,
                        0,
                        ConfigurationMutability.RESTART_REQUIRED));
        assertConfigurationError(
                Code.INVALID_DEFINITION,
                () -> new ConfigurationResolution(
                        "runtime.worker.id", "value", ConfigurationValueType.STRING, Source.DEFAULT, 1, null));
        assertNotNull(first.key());
    }

    private static ConfigurationDefinition definition(
            String key,
            ConfigurationValueType type,
            Set<ConfigurationScope> overrideScopes,
            boolean required,
            ConfigurationConstraints constraints,
            String defaultValue) {
        return new ConfigurationDefinition(
                key,
                "runtime",
                type,
                Set.of(ConfigurationScope.DEPLOYMENT),
                overrideScopes == null ? Set.of() : overrideScopes,
                defaultValue,
                required,
                ConfigurationSensitivity.INTERNAL,
                ConfigurationMutability.RESTART_REQUIRED,
                READ,
                WRITE,
                1,
                constraints);
    }

    private static void rejectDefinition(
            Code expected,
            String key,
            String owner,
            ConfigurationValueType type,
            Set<ConfigurationScope> allowedScopes,
            Set<ConfigurationScope> overrideScopes,
            String defaultValue,
            boolean required,
            ConfigurationConstraints constraints) {
        assertConfigurationError(
                expected,
                () -> new ConfigurationDefinition(
                        key,
                        owner,
                        type,
                        allowedScopes,
                        overrideScopes,
                        defaultValue,
                        required,
                        ConfigurationSensitivity.INTERNAL,
                        ConfigurationMutability.RESTART_REQUIRED,
                        READ,
                        WRITE,
                        1,
                        constraints));
    }

    private static void assertConfigurationError(Code expected, Executable executable) {
        ConfigurationException failure = assertThrows(ConfigurationException.class, executable);
        assertEquals(expected, failure.code());
        assertEquals(expected.name(), failure.getMessage());
    }

    private static final class LinkedHashMapBuilder {
        private final Map<String, String> values = new HashMap<>();

        private LinkedHashMapBuilder put(String key, String value) {
            values.put(key, value);
            return this;
        }

        private LinkedHashMapBuilder putAll(Map<String, String> all) {
            values.putAll(all);
            return this;
        }

        private Map<String, String> build() {
            return values;
        }
    }
}
