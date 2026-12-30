package com.authoritypro.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.authoritypro.controlcenter.RuntimeBootstrapClient;
import com.authoritypro.controlcenter.RuntimeCommandProcessor;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshScheduler;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapSettings;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.InstallationKeyProvider;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeBootstrapConfiguration;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeCommandScheduler;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.Signature;
import java.time.Duration;
import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class RuntimeBootstrapConfigurationTest {
    private static final String PASSWORD = "dev-keystore-pass";

    @TempDir
    Path directory;

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withBean(DataSource.class, () -> mock(DataSource.class))
                .withUserConfiguration(RuntimeBootstrapConfiguration.class);
    }

    private Path writeKeystore() throws Exception {
        Path file = directory.resolve("installation.p12");
        KeyPair keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        KeyStore keystore = KeyStore.getInstance("PKCS12");
        keystore.load(null, null);
        KeyStore.PasswordProtection protection = new KeyStore.PasswordProtection(PASSWORD.toCharArray());
        keystore.setEntry(
                "installation",
                new KeyStore.SecretKeyEntry(new SecretKeySpec(keys.getPrivate().getEncoded(), "Ed25519")),
                protection);
        keystore.setEntry(
                "installation.public",
                new KeyStore.SecretKeyEntry(new SecretKeySpec(keys.getPublic().getEncoded(), "Ed25519")),
                protection);
        try (OutputStream output = Files.newOutputStream(file)) {
            keystore.store(output, PASSWORD.toCharArray());
        }
        return file;
    }

    private String[] configuredProperties(Path keystore) {
        return new String[] {
            RuntimeBootstrapConfiguration.CONFIGURED_PROPERTY + "=true",
            "authority.bootstrap.base-url=https://control.example.test/",
            "authority.bootstrap.installation-id=installation-1",
            "authority.bootstrap.instance-id=instance-1",
            "authority.bootstrap.customer-id=customer-1",
            "authority.bootstrap.edition=pro",
            "authority.bootstrap.environment=production",
            "authority.bootstrap.cache-path="
                    + directory.resolve("cache.json").toString().replace('\\', '/'),
            "authority.bootstrap.key-provider=pkcs12-dev",
            "authority.bootstrap.keystore-path=" + keystore.toString().replace('\\', '/'),
            "authority.bootstrap.keystore-password=" + PASSWORD,
            "authority.bootstrap.timeout-ms=2500"
        };
    }

    @Test
    void startsDisabledWithoutBootstrapProperties() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(BootstrapSettings.class);
            assertThat(context.getBean(BootstrapSettings.class).enabled()).isFalse();
            assertThat(context).doesNotHaveBean(RuntimeBootstrapClient.class);
            assertThat(context).doesNotHaveBean(InstallationKeyProvider.class);
            assertThat(context).doesNotHaveBean(BootstrapRefreshScheduler.class);
            assertThat(context).doesNotHaveBean(RuntimeCommandProcessor.class);
            assertThat(context).doesNotHaveBean(RuntimeCommandScheduler.class);
        });
    }

    @Test
    void wiresAConfiguredClientThatSignsWithTheProviderKey() throws Exception {
        Path keystore = writeKeystore();
        runner().withPropertyValues(configuredProperties(keystore)).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(BootstrapSettings.class);
            assertThat(context).hasSingleBean(InstallationKeyProvider.class);
            assertThat(context).hasSingleBean(RuntimeBootstrapClient.class);
            assertThat(context).hasSingleBean(BootstrapRefreshScheduler.class);
            assertThat(context).hasSingleBean(RuntimeCommandProcessor.class);
            assertThat(context).hasSingleBean(RuntimeCommandScheduler.class);
            assertThat(context.getBean(BootstrapRefreshScheduler.class)
                            .snapshot()
                            .mode())
                    .isEqualTo(BootstrapRefreshScheduler.Mode.IDLE);
            assertThat(context.getBean(BootstrapRefreshScheduler.class)
                            .snapshot()
                            .inFlight())
                    .isFalse();
            RuntimeCommandScheduler commandScheduler = context.getBean(RuntimeCommandScheduler.class);
            assertThat(commandScheduler.snapshot().mode()).isEqualTo(RuntimeCommandScheduler.Mode.IDLE);
            assertThat(commandScheduler.snapshot().commandsInFlight()).isFalse();
            assertThat(commandScheduler.snapshot().telemetryInFlight()).isFalse();
            assertThat(commandScheduler.snapshot().nextCommandsAt()).isNull();
            assertThat(commandScheduler.snapshot().nextTelemetryAt()).isNull();
            Path ledgerPath = context.getBean(RuntimeCommandProcessor.class).ledgerPath();
            assertThat(ledgerPath)
                    .isEqualTo(directory.resolve("commands-ledger.json").normalize());
            assertThat(Files.exists(ledgerPath)).isFalse();
            InstallationKeyProvider provider = context.getBean(InstallationKeyProvider.class);
            RuntimeBootstrapClient client = context.getBean(RuntimeBootstrapClient.class);
            RuntimeBootstrapClient.Config config = client.config();
            assertThat(config.baseUrl().toString()).isEqualTo("https://control.example.test");
            assertThat(config.installationId()).isEqualTo("installation-1");
            assertThat(config.expected().instanceId()).isEqualTo("instance-1");
            assertThat(config.expected().customerId()).isEqualTo("customer-1");
            assertThat(config.expected().edition()).isEqualTo("pro");
            assertThat(config.expected().environment()).isEqualTo("production");
            assertThat(config.cachePath())
                    .isEqualTo(directory.resolve("cache.json").normalize());
            assertThat(config.timeout()).isEqualTo(Duration.ofMillis(2500));
            Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(config.privateKey());
            signer.update("probe".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] signature = signer.sign();
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(provider.publicKey());
            verifier.update("probe".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            assertThat(verifier.verify(signature)).isTrue();
        });
    }

    @Test
    void refusesStartupOnPartialConfiguration() {
        runner().withPropertyValues(
                        RuntimeBootstrapConfiguration.CONFIGURED_PROPERTY + "=true",
                        "authority.bootstrap.base-url=https://control.example.test")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasRootCauseMessage("BOOTSTRAP_CONFIGURATION_INVALID");
                });
    }

    @Test
    void refusesStartupWhenTheKeystoreIsUnavailable() {
        runner().withPropertyValues(configuredProperties(directory.resolve("absent.p12")))
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasRootCauseMessage("BOOTSTRAP_KEY_UNAVAILABLE");
                });
    }

    @Test
    void staysAbsentWithoutTheRuntimeDatasource() {
        new ApplicationContextRunner()
                .withUserConfiguration(RuntimeBootstrapConfiguration.class)
                .withPropertyValues(configuredProperties(directory.resolve("absent.p12")))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(BootstrapSettings.class);
                    assertThat(context).doesNotHaveBean(RuntimeBootstrapClient.class);
                    assertThat(context).doesNotHaveBean(RuntimeCommandProcessor.class);
                    assertThat(context).doesNotHaveBean(RuntimeCommandScheduler.class);
                });
    }
}
