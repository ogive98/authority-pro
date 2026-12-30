package com.authoritypro.launch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.authoritypro.platform.AuthorityProApplication.SkeletonSettings;
import com.authoritypro.platform.identity.application.OidcSettings;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapSettings;
import com.authoritypro.platform.runtime.infrastructure.persistence.LocalDatabase;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class SkeletonSettingsTest {
    @Test
    void acceptsTheSkeletonModeWithoutADatabaseAndRefusesTheDatabaseModesWithoutASelection() {
        assertThat(SkeletonSettings.from(
                                Map.of("AUTHORITY_PRO_MODE", "skeleton-local"), new Properties(), new String[0])
                        .mode())
                .isEqualTo(SkeletonSettings.Mode.SKELETON_LOCAL);
        for (String mode : new String[] {
            "data-local",
            "migrate-local",
            "provision-local",
            "disable-local",
            "enable-local",
            "reset-local",
            "revoke-sessions-local"
        }) {
            assertThatThrownBy(() ->
                            SkeletonSettings.from(Map.of("AUTHORITY_PRO_MODE", mode), new Properties(), new String[0]))
                    .hasMessage("MAIN_DATABASE_NOT_QUALIFIED");
        }
        assertThat(SkeletonSettings.class.getRecordComponents()).hasSize(1);
        assertThat(SkeletonSettings.class.getRecordComponents()[0].getName()).isEqualTo("mode");
    }

    @Test
    void refusesMissingAndUnknownModesWithoutEchoingInput() {
        assertThatThrownBy(() -> SkeletonSettings.from(Map.of(), new Properties(), new String[0]))
                .hasMessage("MODE_REQUIRED");
        assertThatThrownBy(() -> SkeletonSettings.from(
                        Map.of("AUTHORITY_PRO_MODE", "private-input"), new Properties(), new String[0]))
                .hasMessage("MODE_INVALID");
    }

    @Test
    void rejectsUnknownApplicationKeysAndSpringOverrides() {
        for (String key : new String[] {
            "AUTHORITY_PRO_UNKNOWN",
            "SERVER_ADDRESS",
            "MANAGEMENT_SERVER_PORT",
            "SPRING_APPLICATION_JSON",
            "SPRING_CONFIG_LOCATION",
            "SPRING_PROFILES_ACTIVE",
            "PGHOST",
            "PGPORT",
            "PGDATABASE",
            "PGUSER",
            "PGPASSWORD",
            "PGSERVICE",
            "PGOPTIONS",
            "AUTHORITY_PRO_PASSWORD",
            "DATABASE_URL",
            "DB_PASSWORD",
            "JDBC_URL",
            "FLYWAY_URL",
            "HIKARI_PASSWORD"
        }) {
            var environment = new HashMap<>(Map.of("AUTHORITY_PRO_MODE", "skeleton-local"));
            environment.put(key, "private-input");
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("ENVIRONMENT_OVERRIDE_FORBIDDEN");
        }
    }

    @Test
    void rejectsJavaAndCommandLineSecurityOverrides() {
        for (String key : new String[] {
            "spring.config.import",
            "server.address",
            "management.server.port",
            "authority.mode",
            "jdbc.url",
            "flyway.password",
            "hikari.password",
            "com.zaxxer.hikari.blockUntilFilled",
            "org.postgresql.forcebinary",
            "database.url",
            "db.password"
        }) {
            var system = new Properties();
            system.setProperty(key, "private-input");
            assertThatThrownBy(() -> SkeletonSettings.from(
                            Map.of("AUTHORITY_PRO_MODE", "skeleton-local"), system, new String[0]))
                    .hasMessage("SYSTEM_OVERRIDE_FORBIDDEN");
        }
        assertThatThrownBy(() -> SkeletonSettings.from(
                        Map.of("AUTHORITY_PRO_MODE", "skeleton-local"),
                        new Properties(),
                        new String[] {"--server.address=0.0.0.0"}))
                .hasMessage("COMMAND_LINE_DISABLED");
    }

    @Test
    void allowsOidcEnvironmentKeysInSkeletonMode() {
        for (String key : OidcSettings.ENVIRONMENT_KEYS) {
            var environment = new HashMap<>(Map.of("AUTHORITY_PRO_MODE", "skeleton-local"));
            environment.put(key, "private-input");
            assertThat(SkeletonSettings.from(environment, new Properties(), new String[0])
                            .mode())
                    .isEqualTo(SkeletonSettings.Mode.SKELETON_LOCAL);
        }
        var unknown = new HashMap<>(Map.of("AUTHORITY_PRO_MODE", "skeleton-local"));
        unknown.put("AUTHORITY_PRO_OIDC_UNKNOWN", "private-input");
        assertThatThrownBy(() -> SkeletonSettings.from(unknown, new Properties(), new String[0]))
                .hasMessage("ENVIRONMENT_OVERRIDE_FORBIDDEN");
    }

    @Test
    void allowsBootstrapEnvironmentKeysInSkeletonMode() {
        for (String key : BootstrapSettings.ENVIRONMENT_KEYS) {
            var environment = new HashMap<>(Map.of("AUTHORITY_PRO_MODE", "skeleton-local"));
            environment.put(key, "private-input");
            assertThat(SkeletonSettings.from(environment, new Properties(), new String[0])
                            .mode())
                    .isEqualTo(SkeletonSettings.Mode.SKELETON_LOCAL);
        }
        var unknown = new HashMap<>(Map.of("AUTHORITY_PRO_MODE", "skeleton-local"));
        unknown.put("AUTHORITY_PRO_BOOTSTRAP_UNKNOWN", "private-input");
        assertThatThrownBy(() -> SkeletonSettings.from(unknown, new Properties(), new String[0]))
                .hasMessage("ENVIRONMENT_OVERRIDE_FORBIDDEN");
    }

    @Test
    void allowsOnlyTheDisposableEvidenceDatabaseSelection() {
        for (var entry : Map.of(
                        "skeleton-local",
                        SkeletonSettings.Mode.SKELETON_LOCAL,
                        "data-local",
                        SkeletonSettings.Mode.DATA_LOCAL,
                        "migrate-local",
                        SkeletonSettings.Mode.MIGRATE_LOCAL,
                        "provision-local",
                        SkeletonSettings.Mode.PROVISION_LOCAL,
                        "disable-local",
                        SkeletonSettings.Mode.DISABLE_LOCAL,
                        "enable-local",
                        SkeletonSettings.Mode.ENABLE_LOCAL,
                        "reset-local",
                        SkeletonSettings.Mode.RESET_LOCAL,
                        "revoke-sessions-local",
                        SkeletonSettings.Mode.REVOKE_SESSIONS_LOCAL)
                .entrySet()) {
            var environment = new HashMap<>(Map.of(
                    "AUTHORITY_PRO_MODE",
                    entry.getKey(),
                    "AUTHORITY_PRO_DATABASE",
                    LocalDatabase.DISPOSABLE_TEST_DATABASE));
            assertThat(SkeletonSettings.from(environment, new Properties(), new String[0])
                            .mode())
                    .isEqualTo(entry.getValue());
        }
        for (String selection : new String[] {
            "authority_pro",
            "postgres",
            "",
            "private-input",
            "authority_pro_l07_ui_test2",
            "Authority_pro_l07_ui_test",
            "authority_pro_l07_ui_test "
        }) {
            var environment =
                    new HashMap<>(Map.of("AUTHORITY_PRO_MODE", "data-local", "AUTHORITY_PRO_DATABASE", selection));
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("DATABASE_SELECTION_INVALID");
        }
    }

    @Test
    void allowsTheCopyRehearsalDatabaseSelectionOnlyForSuiteModes() {
        for (Map.Entry<String, SkeletonSettings.Mode> entry : Map.of(
                        "migrate-local", SkeletonSettings.Mode.MIGRATE_LOCAL,
                        "data-local", SkeletonSettings.Mode.DATA_LOCAL,
                        "provision-local", SkeletonSettings.Mode.PROVISION_LOCAL,
                        "disable-local", SkeletonSettings.Mode.DISABLE_LOCAL,
                        "enable-local", SkeletonSettings.Mode.ENABLE_LOCAL,
                        "reset-local", SkeletonSettings.Mode.RESET_LOCAL,
                        "revoke-sessions-local", SkeletonSettings.Mode.REVOKE_SESSIONS_LOCAL)
                .entrySet()) {
            assertThat(SkeletonSettings.from(
                                    Map.of(
                                            "AUTHORITY_PRO_MODE",
                                            entry.getKey(),
                                            "AUTHORITY_PRO_DATABASE",
                                            LocalDatabase.COPY_REHEARSAL_DATABASE),
                                    new Properties(),
                                    new String[0])
                            .mode())
                    .isEqualTo(entry.getValue());
        }
        assertThatThrownBy(() -> SkeletonSettings.from(
                        Map.of(
                                "AUTHORITY_PRO_MODE",
                                "skeleton-local",
                                "AUTHORITY_PRO_DATABASE",
                                LocalDatabase.COPY_REHEARSAL_DATABASE),
                        new Properties(),
                        new String[0]))
                .hasMessage("DATABASE_SELECTION_INVALID");
        assertThatThrownBy(() -> SkeletonSettings.from(
                        Map.of("AUTHORITY_PRO_DATABASE", LocalDatabase.COPY_REHEARSAL_DATABASE),
                        new Properties(),
                        new String[0]))
                .hasMessage("MODE_REQUIRED");
        assertThatThrownBy(() -> SkeletonSettings.from(
                        Map.of("AUTHORITY_PRO_MODE", "migrate-local"), new Properties(), new String[0]))
                .hasMessage("MAIN_DATABASE_NOT_QUALIFIED");
        for (String selection : new String[] {
            "authority_pro_copy_rehearsal2",
            "Authority_pro_copy_rehearsal",
            "authority_pro_copy_rehearsal ",
            "authority_pro_copy_rehearsal_",
            ""
        }) {
            var environment =
                    new HashMap<>(Map.of("AUTHORITY_PRO_MODE", "migrate-local", "AUTHORITY_PRO_DATABASE", selection));
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("DATABASE_SELECTION_INVALID");
        }
    }

    @Test
    void acceptsStagingBootstrapModesOnlyWithFixedLoopbackCoordinatesAndNoSelection() {
        for (String mode : new String[] {"migrate-staging-local", "verify-staging-local"}) {
            Map<String, String> environment = Map.of(
                    "AUTHORITY_PRO_MODE",
                    mode,
                    "AUTHORITY_PRO_DB_HOST",
                    LocalDatabase.STAGING_HOST,
                    "AUTHORITY_PRO_DB_PORT",
                    "5434");
            assertThat(SkeletonSettings.from(environment, new Properties(), new String[0])
                            .mode()
                            .name()
                            .toLowerCase()
                            .replace('_', '-'))
                    .isEqualTo(mode);
            Map<String, String> selected = new HashMap<>(environment);
            selected.put("AUTHORITY_PRO_DATABASE", LocalDatabase.STAGING_DATABASE);
            assertThatThrownBy(() -> SkeletonSettings.from(selected, new Properties(), new String[0]))
                    .hasMessage("DATABASE_SELECTION_INVALID");
            Map<String, String> selectedMain = new HashMap<>(environment);
            selectedMain.put("AUTHORITY_PRO_DATABASE", "authority_pro");
            assertThatThrownBy(() -> SkeletonSettings.from(selectedMain, new Properties(), new String[0]))
                    .hasMessage("DATABASE_SELECTION_INVALID");
            for (String host : new String[] {null, "", "localhost", "10.0.0.1", "::1"}) {
                Map<String, String> invalidHost = new HashMap<>(environment);
                if (host == null) invalidHost.remove("AUTHORITY_PRO_DB_HOST");
                else invalidHost.put("AUTHORITY_PRO_DB_HOST", host);
                assertThatThrownBy(() -> SkeletonSettings.from(invalidHost, new Properties(), new String[0]))
                        .hasMessage("STAGING_DATABASE_INVALID");
            }
            for (String port : new String[] {null, "", "0", "65536", "05434", "-1", "abc"}) {
                Map<String, String> invalidPort = new HashMap<>(environment);
                if (port == null) invalidPort.remove("AUTHORITY_PRO_DB_PORT");
                else invalidPort.put("AUTHORITY_PRO_DB_PORT", port);
                assertThatThrownBy(() -> SkeletonSettings.from(invalidPort, new Properties(), new String[0]))
                        .hasMessage("STAGING_DATABASE_INVALID");
            }
            for (String key : new String[] {
                "AUTHORITY_PRO_RUNTIME_PASSWORD_FILE",
                "AUTHORITY_PRO_PUBLIC_URL",
                "AUTHORITY_PRO_TRUSTED_PROXIES",
                "AUTHORITY_PRO_WORKER_ID",
                "AUTHORITY_PRO_OIDC_ISSUER",
                "AUTHORITY_PRO_BOOTSTRAP_BASE_URL"
            }) {
                Map<String, String> override = new HashMap<>(environment);
                override.put(key, "private-input");
                assertThatThrownBy(() -> SkeletonSettings.from(override, new Properties(), new String[0]))
                        .hasMessage("ENVIRONMENT_OVERRIDE_FORBIDDEN")
                        .message()
                        .doesNotContain("private-input");
            }
            for (String key : new String[] {OidcSettings.CLIENT_SECRET_ENV, BootstrapSettings.KEYSTORE_PASSWORD_ENV}) {
                Map<String, String> secret = new HashMap<>(environment);
                secret.put(key, "private-input");
                assertThatThrownBy(() -> SkeletonSettings.from(secret, new Properties(), new String[0]))
                        .hasMessage("SECRET_ENVIRONMENT_FORBIDDEN")
                        .message()
                        .doesNotContain("private-input");
            }
        }
    }

    @Test
    void acceptsStagingModeAndKeepsProductionModeRefused() {
        assertThat(SkeletonSettings.from(stagingEnvironment(), new Properties(), new String[0])
                        .mode())
                .isEqualTo(SkeletonSettings.Mode.STAGING);
        assertThatThrownBy(() -> SkeletonSettings.from(
                        Map.of("AUTHORITY_PRO_MODE", "production"), new Properties(), new String[0]))
                .hasMessage("MODE_INVALID");
        Map<String, String> withSecretFile = stagingEnvironment();
        withSecretFile.put(OidcSettings.CLIENT_SECRET_FILE_ENV, "private-input");
        assertThat(SkeletonSettings.from(withSecretFile, new Properties(), new String[0])
                        .mode())
                .isEqualTo(SkeletonSettings.Mode.STAGING);
        Map<String, String> blankSecret = stagingEnvironment();
        blankSecret.put(OidcSettings.CLIENT_SECRET_ENV, "  ");
        assertThat(SkeletonSettings.from(blankSecret, new Properties(), new String[0])
                        .mode())
                .isEqualTo(SkeletonSettings.Mode.STAGING);
        for (String key : new String[] {OidcSettings.CLIENT_SECRET_ENV, BootstrapSettings.KEYSTORE_PASSWORD_ENV}) {
            Map<String, String> environment = stagingEnvironment();
            environment.put(key, "private-input");
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("SECRET_ENVIRONMENT_FORBIDDEN")
                    .message()
                    .doesNotContain("private-input");
        }
    }

    @Test
    void refusesInvalidStagingConfigurationWithFixedCategoriesAndNoEcho() {
        for (String url : new String[] {null, "", "  ", "http://pro.example.test", "not a url"}) {
            Map<String, String> environment = stagingEnvironment();
            if (url == null) environment.remove("AUTHORITY_PRO_PUBLIC_URL");
            else environment.put("AUTHORITY_PRO_PUBLIC_URL", url);
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("PRODUCTION_HTTPS_URL_REQUIRED")
                    .message()
                    .doesNotContain("pro.example.test");
        }
        for (String proxy : new String[] {null, "", "   "}) {
            Map<String, String> environment = stagingEnvironment();
            if (proxy == null) environment.remove("AUTHORITY_PRO_TRUSTED_PROXIES");
            else environment.put("AUTHORITY_PRO_TRUSTED_PROXIES", proxy);
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("PRODUCTION_PROXY_TRUST_REQUIRED");
        }
        for (String proxy : new String[] {".*", ".+", "^$", "10.0.0.10,,10.0.0.11", ",10.0.0.10"}) {
            Map<String, String> environment = stagingEnvironment();
            environment.put("AUTHORITY_PRO_TRUSTED_PROXIES", proxy);
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("PRODUCTION_PROXY_TRUST_TOO_BROAD")
                    .message()
                    .doesNotContain(proxy);
        }
        for (String worker : new String[] {null, "", "bad worker", "-bad", "a".repeat(129)}) {
            Map<String, String> environment = stagingEnvironment();
            if (worker == null) environment.remove("AUTHORITY_PRO_WORKER_ID");
            else environment.put("AUTHORITY_PRO_WORKER_ID", worker);
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("STAGING_WORKER_ID_INVALID");
        }
        for (String host : new String[] {null, "", "localhost", "10.0.0.1", "::1"}) {
            Map<String, String> environment = stagingEnvironment();
            if (host == null) environment.remove("AUTHORITY_PRO_DB_HOST");
            else environment.put("AUTHORITY_PRO_DB_HOST", host);
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("STAGING_DATABASE_INVALID");
        }
        for (String port : new String[] {null, "", "0", "65536", "05432", "abc", "-1"}) {
            Map<String, String> environment = stagingEnvironment();
            if (port == null) environment.remove("AUTHORITY_PRO_DB_PORT");
            else environment.put("AUTHORITY_PRO_DB_PORT", port);
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("STAGING_DATABASE_INVALID");
        }
        for (String credential : new String[] {null, "", "  ", "private-input", "relative/path"}) {
            Map<String, String> environment = stagingEnvironment();
            if (credential == null) environment.remove("AUTHORITY_PRO_RUNTIME_PASSWORD_FILE");
            else environment.put("AUTHORITY_PRO_RUNTIME_PASSWORD_FILE", credential);
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("STAGING_CREDENTIAL_FILE_INVALID")
                    .message()
                    .doesNotContain("private-input");
        }
        for (String selection : new String[] {
            LocalDatabase.DISPOSABLE_TEST_DATABASE,
            LocalDatabase.COPY_REHEARSAL_DATABASE,
            LocalDatabase.STAGING_DATABASE,
            "authority_pro",
            "private-input"
        }) {
            Map<String, String> environment = stagingEnvironment();
            environment.put("AUTHORITY_PRO_DATABASE", selection);
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("DATABASE_SELECTION_INVALID");
        }
    }

    @Test
    void rejectsStagingKeysOutsideStagingMode() {
        for (String key : List.of(
                "AUTHORITY_PRO_DB_HOST",
                "AUTHORITY_PRO_DB_PORT",
                "AUTHORITY_PRO_RUNTIME_PASSWORD_FILE",
                "AUTHORITY_PRO_PUBLIC_URL",
                "AUTHORITY_PRO_TRUSTED_PROXIES",
                "AUTHORITY_PRO_WORKER_ID")) {
            Map<String, String> environment = new HashMap<>(Map.of("AUTHORITY_PRO_MODE", "skeleton-local"));
            environment.put(key, "private-input");
            assertThatThrownBy(() -> SkeletonSettings.from(environment, new Properties(), new String[0]))
                    .hasMessage("ENVIRONMENT_OVERRIDE_FORBIDDEN");
        }
        Map<String, String> dataLocal = new HashMap<>(Map.of(
                "AUTHORITY_PRO_MODE", "data-local",
                "AUTHORITY_PRO_DATABASE", LocalDatabase.DISPOSABLE_TEST_DATABASE,
                "AUTHORITY_PRO_PUBLIC_URL", "https://pro.example.test"));
        assertThatThrownBy(() -> SkeletonSettings.from(dataLocal, new Properties(), new String[0]))
                .hasMessage("ENVIRONMENT_OVERRIDE_FORBIDDEN");
    }

    private static Map<String, String> stagingEnvironment() {
        Map<String, String> environment = new HashMap<>();
        environment.put("AUTHORITY_PRO_MODE", "staging");
        environment.put("AUTHORITY_PRO_DB_HOST", LocalDatabase.STAGING_HOST);
        environment.put("AUTHORITY_PRO_DB_PORT", "5432");
        environment.put(
                "AUTHORITY_PRO_RUNTIME_PASSWORD_FILE",
                Path.of("runtime-password").toAbsolutePath().toString());
        environment.put("AUTHORITY_PRO_PUBLIC_URL", "https://pro.example.test");
        environment.put("AUTHORITY_PRO_TRUSTED_PROXIES", "10.0.0.10");
        environment.put("AUTHORITY_PRO_WORKER_ID", "authority-pro-staging");
        return environment;
    }
}
