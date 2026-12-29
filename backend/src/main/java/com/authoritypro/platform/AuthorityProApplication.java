package com.authoritypro.platform;

import com.authoritypro.platform.runtime.infrastructure.persistence.LocalDatabase;
import com.zaxxer.hikari.HikariDataSource;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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

        int migrate(InputStream input);

        String[] provisionerSecrets(InputStream input);

        String[] lifecycleSecrets(InputStream input);

        String[] resetSecrets(InputStream input);

        String[] sessionRevocationSecrets(InputStream input);

        HikariDataSource provisioner(String password);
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
            PROVISION_LOCAL,
            DISABLE_LOCAL,
            ENABLE_LOCAL,
            RESET_LOCAL,
            REVOKE_SESSIONS_LOCAL
        }

        public static SkeletonSettings from(Map<String, String> environment, Properties system, String[] arguments) {
            if (arguments.length != 0) {
                throw new IllegalArgumentException("COMMAND_LINE_DISABLED");
            }
            for (String key : environment.keySet()) {
                if (key.equals("AUTHORITY_PRO_DATABASE")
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
                        case "provision-local" -> Mode.PROVISION_LOCAL;
                        case "disable-local" -> Mode.DISABLE_LOCAL;
                        case "enable-local" -> Mode.ENABLE_LOCAL;
                        case "reset-local" -> Mode.RESET_LOCAL;
                        case "revoke-sessions-local" -> Mode.REVOKE_SESSIONS_LOCAL;
                        default -> throw new IllegalArgumentException("MODE_INVALID");
                    };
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

    private static final Map<String, String> OIDC_PROPERTIES = Map.of(
            "AUTHORITY_PRO_OIDC_ISSUER", "authority.oidc.issuer",
            "AUTHORITY_PRO_OIDC_CLIENT_ID", "authority.oidc.client-id",
            "AUTHORITY_PRO_OIDC_CLIENT_SECRET", "authority.oidc.client-secret",
            "AUTHORITY_PRO_OIDC_REDIRECT_URI", "authority.oidc.redirect-uri",
            "AUTHORITY_PRO_OIDC_WEB_ORIGIN", "authority.oidc.web-origin",
            "AUTHORITY_PRO_OIDC_EDITION", "authority.oidc.edition",
            "AUTHORITY_PRO_OIDC_AUDIENCE", "authority.oidc.audience");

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
        if (settings.mode() == SkeletonSettings.Mode.MIGRATE_LOCAL) {
            throw new IllegalArgumentException("MIGRATION_CONTEXT_FORBIDDEN");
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
        for (var entry : OIDC_PROPERTIES.entrySet()) {
            String value = System.getenv(entry.getKey());
            if (value != null && !value.isBlank()) locked.put(entry.getValue(), value);
        }
        boolean bootstrapConfigured = false;
        for (var entry : BOOTSTRAP_PROPERTIES.entrySet()) {
            String value = System.getenv(entry.getKey());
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
            }
        });
        return application;
    }
}
