package com.authoritypro.platform.runtime.infrastructure.bootstrap;

import com.authoritypro.controlcenter.RuntimeBootstrapClient;
import com.authoritypro.controlcenter.RuntimeCommandProcessor;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Wires the Control Center runtime bootstrap client only when the runtime datasource is installed.
 * Settings come from the locked property source; absent properties leave bootstrap disabled and a
 * partial configuration refuses startup. Nothing in the application calls the client, command
 * processor or command scheduler yet.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnBean(DataSource.class)
public class RuntimeBootstrapConfiguration {
    public static final String CONFIGURED_PROPERTY = "authority.bootstrap.configured";

    @Bean
    BootstrapSettings bootstrapSettings(Environment environment) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put(BootstrapSettings.BASE_URL_ENV, environment.getProperty("authority.bootstrap.base-url"));
        values.put(
                BootstrapSettings.INSTALLATION_ID_ENV, environment.getProperty("authority.bootstrap.installation-id"));
        values.put(BootstrapSettings.INSTANCE_ID_ENV, environment.getProperty("authority.bootstrap.instance-id"));
        values.put(BootstrapSettings.CUSTOMER_ID_ENV, environment.getProperty("authority.bootstrap.customer-id"));
        values.put(BootstrapSettings.EDITION_ENV, environment.getProperty("authority.bootstrap.edition"));
        values.put(BootstrapSettings.ENVIRONMENT_ENV, environment.getProperty("authority.bootstrap.environment"));
        values.put(BootstrapSettings.CACHE_PATH_ENV, environment.getProperty("authority.bootstrap.cache-path"));
        values.put(BootstrapSettings.KEY_PROVIDER_ENV, environment.getProperty("authority.bootstrap.key-provider"));
        values.put(BootstrapSettings.KEYSTORE_PATH_ENV, environment.getProperty("authority.bootstrap.keystore-path"));
        values.put(
                BootstrapSettings.KEYSTORE_PASSWORD_ENV,
                environment.getProperty("authority.bootstrap.keystore-password"));
        values.put(BootstrapSettings.KEY_ALIAS_ENV, environment.getProperty("authority.bootstrap.key-alias"));
        values.put(BootstrapSettings.TIMEOUT_MS_ENV, environment.getProperty("authority.bootstrap.timeout-ms"));
        return BootstrapSettings.from(values);
    }

    @Bean
    @ConditionalOnProperty(name = CONFIGURED_PROPERTY, havingValue = "true")
    InstallationKeyProvider installationKeyProvider(BootstrapSettings bootstrapSettings) {
        return InstallationKeyProviders.create(bootstrapSettings);
    }

    @Bean
    @ConditionalOnProperty(name = CONFIGURED_PROPERTY, havingValue = "true")
    RuntimeBootstrapClient runtimeBootstrapClient(
            BootstrapSettings bootstrapSettings, InstallationKeyProvider installationKeyProvider) {
        return new RuntimeBootstrapClient(new RuntimeBootstrapClient.Config(
                bootstrapSettings.baseUrl(),
                bootstrapSettings.installationId(),
                installationKeyProvider.signingKey(),
                bootstrapSettings.cachePath(),
                bootstrapSettings.expected(),
                bootstrapSettings.timeout(),
                () -> Instant.now(),
                null));
    }

    @Bean
    @ConditionalOnProperty(name = CONFIGURED_PROPERTY, havingValue = "true")
    BootstrapRefreshScheduler bootstrapRefreshScheduler(
            RuntimeBootstrapClient runtimeBootstrapClient, ObjectProvider<MeterRegistry> meterRegistry) {
        BootstrapRefreshObservability observability =
                new BootstrapRefreshObservability(meterRegistry.getIfAvailable(), null, () -> Instant.now());
        return new BootstrapRefreshScheduler(runtimeBootstrapClient, observability, () -> Instant.now(), null, null);
    }

    @Bean
    @ConditionalOnProperty(name = CONFIGURED_PROPERTY, havingValue = "true")
    RuntimeCommandProcessor runtimeCommandProcessor(
            RuntimeBootstrapClient runtimeBootstrapClient, InstallationKeyProvider installationKeyProvider) {
        return new RuntimeCommandProcessor(
                runtimeBootstrapClient,
                RuntimeCommandProcessor.DEFAULT_APP_VERSION,
                installationKeyProvider.providerId());
    }

    @Bean
    @ConditionalOnProperty(name = CONFIGURED_PROPERTY, havingValue = "true")
    RuntimeCommandScheduler runtimeCommandScheduler(
            RuntimeCommandProcessor runtimeCommandProcessor, ObjectProvider<MeterRegistry> meterRegistry) {
        RuntimeCommandObservability observability =
                new RuntimeCommandObservability(meterRegistry.getIfAvailable(), null, () -> Instant.now());
        return new RuntimeCommandScheduler(
                runtimeCommandProcessor, () -> Instant.now(), null, null, null, observability);
    }
}
