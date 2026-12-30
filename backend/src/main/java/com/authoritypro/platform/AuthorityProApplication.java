package com.authoritypro.platform;

import com.authoritypro.platform.runtime.infrastructure.persistence.LocalDatabase;
import com.zaxxer.hikari.HikariDataSource;
import java.io.InputStream;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.UUID;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.web.context.support.StandardServletEnvironment;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class AuthorityProApplication {
    public interface DatabaseBootstrap {
        HikariDataSource runtime(InputStream input);

        HikariDataSource stagingRuntime(String host, int port, String credentialFile);

        int migrate(InputStream input);

        int migrateStaging(int port, InputStream input);

        void verifyStaging(int port, InputStream input);

        String[] provisionerSecrets(InputStream input);

        String[] lifecycleSecrets(InputStream input);

        String[] resetSecrets(InputStream input);

        String[] sessionRevocationSecrets(InputStream input);

        HikariDataSource provisioner(String password);
    }

    /** Identity owns the OIDC settings contract; the entrypoint only asks for fail-closed prevalidation. */
    public interface StagingOidcValidator {
        void validate(Map<String, String> environment);
    }

    /** Runtime owns HTTP profile and worker-id rules; the entrypoint only consumes validated values. */
    public interface StagingRuntimeValidator {
        StagingRuntimeSettings validate(String publicUrl, String trustedProxies, String workerId);
    }

    public record StagingRuntimeSettings(String publicUrl, String trustedProxies, String workerId) {
        public StagingRuntimeSettings {
            Objects.requireNonNull(publicUrl);
            Objects.requireNonNull(trustedProxies);
            Objects.requireNonNull(workerId);
        }
    }

    /** Identity owns the bootstrap use case; the entrypoint only supplies the provisioner transaction. */
    public interface OperatorProvisioner {
        void provision(Connection connection, String login, char[] password);
    }

    /** Identity owns the administrative lifecycle; the entrypoint only supplies the transaction. */
    public interface OperatorAccountLifecycle {
        AccountChange setEnabled(Connection connection, String login, boolean enabled);
    }

    /** Identity owns the guarded password reset; the entrypoint only supplies the transaction. */
    public interface OperatorPasswordReset {
        PasswordResetOutcome reset(Connection connection, String login, char[] newPassword, char[] confirmation);
    }

    /** Identity owns operator-issued global session revocation; the entrypoint supplies the transaction. */
    public interface OperatorSessionRevocation {
        SessionRevocationOutcome revoke(Connection connection, String login);
    }

    public record AccountChange(UUID userId, int revision, int sessionsRevoked) {
        public AccountChange {
            Objects.requireNonNull(userId);
            if (revision < 1 || sessionsRevoked < 0) throw new IllegalArgumentException("ACCOUNT_CHANGE_INVALID");
        }
    }

    public record PasswordResetOutcome(UUID userId, int revision, int sessionsRevoked) {
        public PasswordResetOutcome {
            Objects.requireNonNull(userId);
            if (revision < 1 || sessionsRevoked < 0) throw new IllegalArgumentException("PASSWORD_RESET_INVALID");
        }
    }

    public record SessionRevocationOutcome(UUID userId, int sessionsRevoked) {
        public SessionRevocationOutcome {
            Objects.requireNonNull(userId);
            if (sessionsRevoked < 0) throw new IllegalArgumentException("SESSION_REVOCATION_INVALID");
        }
    }

    private static DatabaseBootstrap databaseBootstrap() {
        return singleService(DatabaseBootstrap.class, "DATABASE_STARTUP_REFUSED");
    }

    private static OperatorProvisioner operatorProvisioner() {
        return singleService(OperatorProvisioner.class, "PROVISIONING_REFUSED");
    }

    private static OperatorAccountLifecycle operatorAccountLifecycle() {
        return singleService(OperatorAccountLifecycle.class, "LIFECYCLE_REFUSED");
    }

    private static OperatorPasswordReset operatorPasswordReset() {
        return singleService(OperatorPasswordReset.class, "PASSWORD_RESET_REFUSED");
    }

    private static OperatorSessionRevocation operatorSessionRevocation() {
        return singleService(OperatorSessionRevocation.class, "SESSIONS_REVOKE_REFUSED");
    }

    private static <T> T singleService(Class<T> type, String refusal) {
        try {
            var providers = ServiceLoader.load(type).iterator();
            if (!providers.hasNext()) throw new IllegalStateException(refusal);
            var provider = providers.next();
            if (providers.hasNext()) throw new IllegalStateException(refusal);
            return provider;
        } catch (ServiceConfigurationError failure) {
            throw new IllegalStateException(refusal);
        }
    }

    public record SkeletonSettings(Mode mode) {
        public SkeletonSettings {
            Objects.requireNonNull(mode);
        }

        public enum Mode {
            SKELETON_LOCAL,
            DATA_LOCAL,
            MIGRATE_LOCAL,
            MIGRATE_STAGING_LOCAL,
            VERIFY_STAGING_LOCAL,
            PROVISION_LOCAL,
            DISABLE_LOCAL,
            ENABLE_LOCAL,
            RESET_LOCAL,
            REVOKE_SESSIONS_LOCAL,
            STAGING
        }

        public static SkeletonSettings from(Map<String, String> environment, Properties system, String[] arguments) {
            if (arguments.length != 0) {
                throw new IllegalArgumentException("COMMAND_LINE_DISABLED");
            }
            for (String key : environment.keySet()) {
                if (key.equals("AUTHORITY_PRO_DATABASE")
                        || STAGING_PROPERTY_KEYS.contains(key)
                        || OIDC_PROPERTIES.containsKey(key)
                        || BOOTSTRAP_PROPERTIES.containsKey(key)) continue;
                if (key.startsWith("SPRING_")
                        || key.startsWith("SERVER_")
                        || key.startsWith("MANAGEMENT_")
                        || key.startsWith("PG")
                        || key.startsWith("FLYWAY_")
                        || key.startsWith("JDBC_")
                        || key.startsWith("HIKARI_")
                        || key.startsWith("DATABASE_")
                        || key.startsWith("DB_")
                        || (key.startsWith("AUTHORITY_PRO_") && !key.equals("AUTHORITY_PRO_MODE"))) {
                    throw new IllegalArgumentException("ENVIRONMENT_OVERRIDE_FORBIDDEN");
                }
            }
            for (String key : system.stringPropertyNames()) {
                if (key.startsWith("spring.")
                        || key.startsWith("server.")
                        || key.startsWith("management.")
                        || key.startsWith("authority.")
                        || key.startsWith("flyway.")
                        || key.startsWith("jdbc.")
                        || key.startsWith("hikari.")
                        || key.startsWith("com.zaxxer.hikari.")
                        || key.startsWith("org.postgresql.")
                        || key.startsWith("database.")
                        || key.startsWith("db.")) {
                    throw new IllegalArgumentException("SYSTEM_OVERRIDE_FORBIDDEN");
                }
            }
            String selection = environment.get("AUTHORITY_PRO_DATABASE");
            if (selection != null
                    && !LocalDatabase.DISPOSABLE_TEST_DATABASE.equals(selection)
                    && !LocalDatabase.COPY_REHEARSAL_DATABASE.equals(selection)) {
                throw new IllegalArgumentException("DATABASE_SELECTION_INVALID");
            }
            String mode = environment.get("AUTHORITY_PRO_MODE");
            if (mode == null) {
                throw new IllegalArgumentException("MODE_REQUIRED");
            }
            Mode parsed =
                    switch (mode) {
                        case "skeleton-local" -> Mode.SKELETON_LOCAL;
                        case "data-local" -> Mode.DATA_LOCAL;
                        case "migrate-local" -> Mode.MIGRATE_LOCAL;
                        case "migrate-staging-local" -> Mode.MIGRATE_STAGING_LOCAL;
                        case "verify-staging-local" -> Mode.VERIFY_STAGING_LOCAL;
                        case "provision-local" -> Mode.PROVISION_LOCAL;
                        case "disable-local" -> Mode.DISABLE_LOCAL;
                        case "enable-local" -> Mode.ENABLE_LOCAL;
                        case "reset-local" -> Mode.RESET_LOCAL;
                        case "revoke-sessions-local" -> Mode.REVOKE_SESSIONS_LOCAL;
                        case "staging" -> Mode.STAGING;
                        default -> throw new IllegalArgumentException("MODE_INVALID");
                    };
            if (parsed == Mode.STAGING) {
                StagingConfiguration.from(environment);
                return new SkeletonSettings(parsed);
            }
            if (parsed == Mode.MIGRATE_STAGING_LOCAL || parsed == Mode.VERIFY_STAGING_LOCAL) {
                stagingLocalPort(environment);
                return new SkeletonSettings(parsed);
            }
            if (STAGING_PROPERTY_KEYS.stream().anyMatch(key -> present(environment, key))) {
                throw new IllegalArgumentException("ENVIRONMENT_OVERRIDE_FORBIDDEN");
            }
            if (parsed != Mode.SKELETON_LOCAL && selection == null) {
                throw new IllegalArgumentException("MAIN_DATABASE_NOT_QUALIFIED");
            }
            if (LocalDatabase.COPY_REHEARSAL_DATABASE.equals(selection) && parsed == Mode.SKELETON_LOCAL) {
                throw new IllegalArgumentException("DATABASE_SELECTION_INVALID");
            }
            return new SkeletonSettings(parsed);
        }
    }

    public static void main(String[] args) {
        SkeletonSettings settings;
        try {
            settings = SkeletonSettings.from(System.getenv(), System.getProperties(), args);
        } catch (IllegalArgumentException exception) {
            System.err.println("Skeleton startup refused: " + exception.getMessage());
            System.exit(2);
            return;
        }
        if (settings.mode() == SkeletonSettings.Mode.SKELETON_LOCAL) {
            application(settings).run();
            return;
        }
        try {
            if (settings.mode() == SkeletonSettings.Mode.MIGRATE_LOCAL) {
                int count = databaseBootstrap().migrate(System.in);
                System.out.println("MIGRATION_OK count=" + count);
            } else if (settings.mode() == SkeletonSettings.Mode.MIGRATE_STAGING_LOCAL) {
                int count = databaseBootstrap().migrateStaging(stagingLocalPort(System.getenv()), System.in);
                System.out.println("MIGRATION_OK count=" + count);
            } else if (settings.mode() == SkeletonSettings.Mode.VERIFY_STAGING_LOCAL) {
                databaseBootstrap().verifyStaging(stagingLocalPort(System.getenv()), System.in);
                System.out.println("STAGING_DATABASE_OK");
            } else if (settings.mode() == SkeletonSettings.Mode.PROVISION_LOCAL) {
                provisionOperator();
            } else if (settings.mode() == SkeletonSettings.Mode.DISABLE_LOCAL) {
                lifecycleAccount(false);
            } else if (settings.mode() == SkeletonSettings.Mode.ENABLE_LOCAL) {
                lifecycleAccount(true);
            } else if (settings.mode() == SkeletonSettings.Mode.RESET_LOCAL) {
                resetAccount();
            } else if (settings.mode() == SkeletonSettings.Mode.REVOKE_SESSIONS_LOCAL) {
                revokeSessions();
            } else {
                application(settings).run();
            }
        } catch (RuntimeException exception) {
            System.err.println(refusal(settings.mode()));
            System.exit(2);
        }
    }

    private static String refusal(SkeletonSettings.Mode mode) {
        return switch (mode) {
            case PROVISION_LOCAL -> "PROVISIONING_REFUSED";
            case DISABLE_LOCAL, ENABLE_LOCAL -> "LIFECYCLE_REFUSED";
            case RESET_LOCAL -> "PASSWORD_RESET_REFUSED";
            case REVOKE_SESSIONS_LOCAL -> "SESSIONS_REVOKE_REFUSED";
            case STAGING, VERIFY_STAGING_LOCAL -> "STAGING_STARTUP_REFUSED";
            default -> "DATABASE_STARTUP_REFUSED";
        };
    }

    /** Reads provisioner secret, operator login and password; one transaction creates the first operator. */
    private static void provisionOperator() {
        DatabaseBootstrap bootstrap = databaseBootstrap();
        String[] secrets = bootstrap.provisionerSecrets(System.in);
        char[] password = secrets[2].toCharArray();
        try (HikariDataSource source = bootstrap.provisioner(secrets[0]);
                Connection connection = source.getConnection()) {
            connection.setAutoCommit(false);
            try {
                operatorProvisioner().provision(connection, secrets[1], password);
                connection.commit();
            } catch (RuntimeException | SQLException failure) {
                connection.rollback();
                throw new IllegalStateException("PROVISIONING_REFUSED");
            } finally {
                java.util.Arrays.fill(password, '\0');
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("PROVISIONING_REFUSED");
        }
        System.out.println("OPERATOR_PROVISIONED");
    }

    /** Reads provisioner secret and target login; one transaction flips status, purges sessions and audits. */
    private static void lifecycleAccount(boolean enabled) {
        DatabaseBootstrap bootstrap = databaseBootstrap();
        String[] secrets = bootstrap.lifecycleSecrets(System.in);
        try (HikariDataSource source = bootstrap.provisioner(secrets[0]);
                Connection connection = source.getConnection()) {
            connection.setAutoCommit(false);
            try {
                AccountChange change = operatorAccountLifecycle().setEnabled(connection, secrets[1], enabled);
                connection.commit();
                System.out.println((enabled ? "ACCOUNT_ENABLED" : "ACCOUNT_DISABLED") + " sessions="
                        + change.sessionsRevoked() + " revision=" + change.revision());
            } catch (RuntimeException | SQLException failure) {
                connection.rollback();
                throw new IllegalStateException("LIFECYCLE_REFUSED");
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("LIFECYCLE_REFUSED");
        }
    }

    /** Reads provisioner secret, target login, new password and confirmation; one guarded transaction. */
    private static void resetAccount() {
        DatabaseBootstrap bootstrap = databaseBootstrap();
        String[] secrets = bootstrap.resetSecrets(System.in);
        char[] newPassword = secrets[2].toCharArray();
        char[] confirmation = secrets[3].toCharArray();
        try {
            try (HikariDataSource source = bootstrap.provisioner(secrets[0]);
                    Connection connection = source.getConnection()) {
                connection.setAutoCommit(false);
                try {
                    PasswordResetOutcome outcome =
                            operatorPasswordReset().reset(connection, secrets[1], newPassword, confirmation);
                    connection.commit();
                    System.out.println(
                            "PASSWORD_RESET sessions=" + outcome.sessionsRevoked() + " revision=" + outcome.revision());
                } catch (RuntimeException | SQLException failure) {
                    connection.rollback();
                    throw new IllegalStateException("PASSWORD_RESET_REFUSED");
                }
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("PASSWORD_RESET_REFUSED");
        } finally {
            java.util.Arrays.fill(newPassword, '\0');
            java.util.Arrays.fill(confirmation, '\0');
        }
    }

    /** Reads provisioner secret and target login; one transaction purges sessions and audits. */
    private static void revokeSessions() {
        DatabaseBootstrap bootstrap = databaseBootstrap();
        String[] secrets = bootstrap.sessionRevocationSecrets(System.in);
        try (HikariDataSource source = bootstrap.provisioner(secrets[0]);
                Connection connection = source.getConnection()) {
            connection.setAutoCommit(false);
            try {
                SessionRevocationOutcome outcome = operatorSessionRevocation().revoke(connection, secrets[1]);
                connection.commit();
                System.out.println("SESSIONS_REVOKED sessions=" + outcome.sessionsRevoked());
            } catch (RuntimeException | SQLException failure) {
                connection.rollback();
                throw new IllegalStateException("SESSIONS_REVOKE_REFUSED");
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("SESSIONS_REVOKE_REFUSED");
        }
    }

    private static final List<String> STAGING_PROPERTY_KEYS = List.of(
            "AUTHORITY_PRO_DB_HOST",
            "AUTHORITY_PRO_DB_PORT",
            "AUTHORITY_PRO_RUNTIME_PASSWORD_FILE",
            "AUTHORITY_PRO_PUBLIC_URL",
            "AUTHORITY_PRO_TRUSTED_PROXIES",
            "AUTHORITY_PRO_WORKER_ID");

    private static final Map<String, String> OIDC_PROPERTIES = Map.of(
            "AUTHORITY_PRO_OIDC_ISSUER", "authority.oidc.issuer",
            "AUTHORITY_PRO_OIDC_CLIENT_ID", "authority.oidc.client-id",
            "AUTHORITY_PRO_OIDC_CLIENT_SECRET", "authority.oidc.client-secret",
            "AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE", "authority.oidc.client-secret-file",
            "AUTHORITY_PRO_OIDC_REDIRECT_URI", "authority.oidc.redirect-uri",
            "AUTHORITY_PRO_OIDC_WEB_ORIGIN", "authority.oidc.web-origin",
            "AUTHORITY_PRO_OIDC_EDITION", "authority.oidc.edition",
            "AUTHORITY_PRO_OIDC_AUDIENCE", "authority.oidc.audience");

    private record StagingConfiguration(
            String host,
            int port,
            String runtimePasswordFile,
            String publicUrl,
            String trustedProxies,
            String workerId) {
        static StagingConfiguration from(Map<String, String> environment) {
            if (present(environment, "AUTHORITY_PRO_OIDC_CLIENT_SECRET")
                    || present(environment, "AUTHORITY_PRO_BOOTSTRAP_KEYSTORE_PASSWORD")) {
                throw new IllegalArgumentException("SECRET_ENVIRONMENT_FORBIDDEN");
            }
            if (present(environment, "AUTHORITY_PRO_DATABASE")) {
                throw new IllegalArgumentException("DATABASE_SELECTION_INVALID");
            }
            String host = environment.get("AUTHORITY_PRO_DB_HOST");
            if (!LocalDatabase.STAGING_HOST.equals(host)) {
                throw new IllegalArgumentException("STAGING_DATABASE_INVALID");
            }
            String rawPort = environment.get("AUTHORITY_PRO_DB_PORT");
            if (rawPort == null || !rawPort.matches("[1-9][0-9]{0,4}")) {
                throw new IllegalArgumentException("STAGING_DATABASE_INVALID");
            }
            int port;
            try {
                port = Integer.parseInt(rawPort);
            } catch (NumberFormatException failure) {
                throw new IllegalArgumentException("STAGING_DATABASE_INVALID");
            }
            if (port < 1 || port > 65535) throw new IllegalArgumentException("STAGING_DATABASE_INVALID");
            String credentialFile = credentialFile(environment.get("AUTHORITY_PRO_RUNTIME_PASSWORD_FILE"));
            StagingRuntimeSettings runtimeSettings;
            try {
                runtimeSettings = singleService(StagingRuntimeValidator.class, "STAGING_RUNTIME_POLICY_UNAVAILABLE")
                        .validate(
                                environment.get("AUTHORITY_PRO_PUBLIC_URL"),
                                environment.get("AUTHORITY_PRO_TRUSTED_PROXIES"),
                                environment.get("AUTHORITY_PRO_WORKER_ID"));
            } catch (IllegalArgumentException failure) {
                String message = failure.getMessage();
                throw new IllegalArgumentException(message == null ? "STAGING_RUNTIME_POLICY_UNAVAILABLE" : message);
            } catch (RuntimeException failure) {
                throw new IllegalArgumentException("STAGING_RUNTIME_POLICY_UNAVAILABLE");
            }
            return new StagingConfiguration(
                    host,
                    port,
                    credentialFile,
                    runtimeSettings.publicUrl(),
                    runtimeSettings.trustedProxies(),
                    runtimeSettings.workerId());
        }

        private static String credentialFile(String raw) {
            if (raw == null || raw.isBlank()) {
                throw new IllegalArgumentException("STAGING_CREDENTIAL_FILE_INVALID");
            }
            try {
                Path path = Path.of(raw.trim());
                if (!path.isAbsolute()) throw new IllegalArgumentException("STAGING_CREDENTIAL_FILE_INVALID");
                return path.toString();
            } catch (InvalidPathException failure) {
                throw new IllegalArgumentException("STAGING_CREDENTIAL_FILE_INVALID");
            }
        }
    }

    private static int stagingLocalPort(Map<String, String> environment) {
        if (present(environment, "AUTHORITY_PRO_OIDC_CLIENT_SECRET")
                || present(environment, "AUTHORITY_PRO_BOOTSTRAP_KEYSTORE_PASSWORD")) {
            throw new IllegalArgumentException("SECRET_ENVIRONMENT_FORBIDDEN");
        }
        if (present(environment, "AUTHORITY_PRO_DATABASE")) {
            throw new IllegalArgumentException("DATABASE_SELECTION_INVALID");
        }
        for (String key : List.of(
                "AUTHORITY_PRO_RUNTIME_PASSWORD_FILE",
                "AUTHORITY_PRO_PUBLIC_URL",
                "AUTHORITY_PRO_TRUSTED_PROXIES",
                "AUTHORITY_PRO_WORKER_ID")) {
            if (present(environment, key)) throw new IllegalArgumentException("ENVIRONMENT_OVERRIDE_FORBIDDEN");
        }
        if (OIDC_PROPERTIES.keySet().stream().anyMatch(key -> present(environment, key))
                || BOOTSTRAP_PROPERTIES.keySet().stream().anyMatch(key -> present(environment, key))) {
            throw new IllegalArgumentException("ENVIRONMENT_OVERRIDE_FORBIDDEN");
        }
        if (!LocalDatabase.STAGING_HOST.equals(environment.get("AUTHORITY_PRO_DB_HOST"))) {
            throw new IllegalArgumentException("STAGING_DATABASE_INVALID");
        }
        String rawPort = environment.get("AUTHORITY_PRO_DB_PORT");
        if (rawPort == null || !rawPort.matches("[1-9][0-9]{0,4}")) {
            throw new IllegalArgumentException("STAGING_DATABASE_INVALID");
        }
        int port;
        try {
            port = Integer.parseInt(rawPort);
        } catch (NumberFormatException failure) {
            throw new IllegalArgumentException("STAGING_DATABASE_INVALID");
        }
        if (port < 1 || port > 65535) throw new IllegalArgumentException("STAGING_DATABASE_INVALID");
        return port;
    }

    private static boolean present(Map<String, String> environment, String key) {
        String value = environment.get(key);
        return value != null && !value.isBlank();
    }

    private static Map<String, String> oidcEnvironment(Map<String, String> environment) {
        Map<String, String> oidc = new LinkedHashMap<>();
        for (String key : OIDC_PROPERTIES.keySet()) oidc.put(key, environment.get(key));
        return oidc;
    }

    private static final Map<String, String> BOOTSTRAP_PROPERTIES = Map.ofEntries(
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_BASE_URL", "authority.bootstrap.base-url"),
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_INSTALLATION_ID", "authority.bootstrap.installation-id"),
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_INSTANCE_ID", "authority.bootstrap.instance-id"),
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_CUSTOMER_ID", "authority.bootstrap.customer-id"),
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_EDITION", "authority.bootstrap.edition"),
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_ENVIRONMENT", "authority.bootstrap.environment"),
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_CACHE_PATH", "authority.bootstrap.cache-path"),
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_KEY_PROVIDER", "authority.bootstrap.key-provider"),
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_KEYSTORE_PATH", "authority.bootstrap.keystore-path"),
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_KEYSTORE_PASSWORD", "authority.bootstrap.keystore-password"),
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_KEY_ALIAS", "authority.bootstrap.key-alias"),
            Map.entry("AUTHORITY_PRO_BOOTSTRAP_TIMEOUT_MS", "authority.bootstrap.timeout-ms"));

    public static SpringApplication application(SkeletonSettings settings) {
        if (settings.mode() == SkeletonSettings.Mode.MIGRATE_LOCAL
                || settings.mode() == SkeletonSettings.Mode.MIGRATE_STAGING_LOCAL
                || settings.mode() == SkeletonSettings.Mode.VERIFY_STAGING_LOCAL) {
            throw new IllegalArgumentException("MIGRATION_CONTEXT_FORBIDDEN");
        }
        Map<String, String> configuredEnvironment = System.getenv();
        StagingConfiguration staging = null;
        if (settings.mode() == SkeletonSettings.Mode.STAGING) {
            staging = StagingConfiguration.from(configuredEnvironment);
            singleService(StagingOidcValidator.class, "STAGING_STARTUP_REFUSED")
                    .validate(oidcEnvironment(configuredEnvironment));
        }
        var environment = new StandardServletEnvironment();
        var names = new ArrayList<String>();
        environment.getPropertySources().forEach(source -> names.add(source.getName()));
        names.forEach(environment.getPropertySources()::remove);
        var locked = new LinkedHashMap<String, Object>(Map.of(
                "spring.config.location", "classpath:/authority-skeleton.properties",
                "server.address", "127.0.0.1",
                "server.port", "8080"));
        if (settings.mode() == SkeletonSettings.Mode.DATA_LOCAL) {
            locked.put("logging.level.root", "OFF");
        }
        if (settings.mode() == SkeletonSettings.Mode.STAGING) {
            locked.put("spring.profiles.active", "production");
            locked.put("spring.config.additional-location", "classpath:/authority-skeleton-production.properties");
            locked.put("AUTHORITY_PRO_PUBLIC_URL", staging.publicUrl());
            locked.put("AUTHORITY_PRO_TRUSTED_PROXIES", staging.trustedProxies());
            locked.put("AUTHORITY_PRO_WORKER_ID", staging.workerId());
            locked.put("authority.http.public-url", staging.publicUrl());
            locked.put("authority.http.trusted-proxies", staging.trustedProxies());
            locked.put("authority.runtime.worker-id", staging.workerId());
        }
        for (var entry : OIDC_PROPERTIES.entrySet()) {
            String value = configuredEnvironment.get(entry.getKey());
            if (value != null && !value.isBlank()) locked.put(entry.getValue(), value);
        }
        boolean bootstrapConfigured = false;
        for (var entry : BOOTSTRAP_PROPERTIES.entrySet()) {
            String value = configuredEnvironment.get(entry.getKey());
            if (value != null && !value.isBlank()) {
                locked.put(entry.getValue(), value);
                bootstrapConfigured = true;
            }
        }
        if (bootstrapConfigured) locked.put("authority.bootstrap.configured", "true");
        environment.getPropertySources().addFirst(new MapPropertySource("locked-skeleton", locked));
        var application = new SpringApplication(AuthorityProApplication.class);
        application.setEnvironment(environment);
        application.setAddCommandLineProperties(false);
        application.setBannerMode(Banner.Mode.OFF);
        application.setLogStartupInfo(false);
        HikariDataSource stagingSource = null;
        if (settings.mode() == SkeletonSettings.Mode.STAGING) {
            stagingSource =
                    databaseBootstrap().stagingRuntime(staging.host(), staging.port(), staging.runtimePasswordFile());
        }
        final HikariDataSource stagingDatasource = stagingSource;
        application.addInitializers(context -> {
            var beans = (DefaultListableBeanFactory) context.getBeanFactory();
            beans.registerSingleton("skeletonSettings", settings);
            if (settings.mode() == SkeletonSettings.Mode.DATA_LOCAL) {
                var source = databaseBootstrap().runtime(System.in);
                try {
                    beans.registerSingleton("dataSource", source);
                    beans.registerDisposableBean("dataSource", source::close);
                } catch (RuntimeException exception) {
                    source.close();
                    throw exception;
                }
            } else if (settings.mode() == SkeletonSettings.Mode.STAGING) {
                beans.registerSingleton("dataSource", stagingDatasource);
                beans.registerDisposableBean("dataSource", stagingDatasource::close);
            }
        });
        return application;
    }
}
