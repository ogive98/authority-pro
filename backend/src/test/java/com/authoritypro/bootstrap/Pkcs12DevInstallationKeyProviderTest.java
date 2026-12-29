package com.authoritypro.bootstrap;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.controlcenter.ControlCenterCrypto;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapSettings;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.InstallationKeyProvider;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.InstallationKeyProviders;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.Pkcs12DevInstallationKeyProvider;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.Signature;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Pkcs12DevInstallationKeyProviderTest {
    private static final String ALIAS = "installation";
    private static final String PASSWORD = "dev-keystore-pass";

    @TempDir
    Path directory;

    private static KeyPair keyPair() throws Exception {
        return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    }

    private static void writeKeystore(Path file, KeyPair keys, char[] password) throws Exception {
        KeyStore keystore = KeyStore.getInstance("PKCS12");
        keystore.load(null, null);
        KeyStore.PasswordProtection protection = new KeyStore.PasswordProtection(password);
        keystore.setEntry(
                ALIAS,
                new KeyStore.SecretKeyEntry(new SecretKeySpec(keys.getPrivate().getEncoded(), "Ed25519")),
                protection);
        keystore.setEntry(
                ALIAS + ".public",
                new KeyStore.SecretKeyEntry(new SecretKeySpec(keys.getPublic().getEncoded(), "Ed25519")),
                protection);
        try (OutputStream output = Files.newOutputStream(file)) {
            keystore.store(output, password);
        }
    }

    private static void writeRawKeystore(Path file, byte[] privateBytes, byte[] publicBytes) throws Exception {
        KeyStore keystore = KeyStore.getInstance("PKCS12");
        keystore.load(null, null);
        KeyStore.PasswordProtection protection = new KeyStore.PasswordProtection(PASSWORD.toCharArray());
        keystore.setEntry(ALIAS, new KeyStore.SecretKeyEntry(new SecretKeySpec(privateBytes, "Ed25519")), protection);
        keystore.setEntry(
                ALIAS + ".public", new KeyStore.SecretKeyEntry(new SecretKeySpec(publicBytes, "Ed25519")), protection);
        try (OutputStream output = Files.newOutputStream(file)) {
            keystore.store(output, PASSWORD.toCharArray());
        }
    }

    @Test
    void loadsTheKeyAndSignsWithThePubliclyIdentifiedPair() throws Exception {
        Path file = directory.resolve("installation.p12");
        KeyPair keys = keyPair();
        writeKeystore(file, keys, PASSWORD.toCharArray());
        InstallationKeyProvider provider = Pkcs12DevInstallationKeyProvider.load(file, ALIAS, PASSWORD.toCharArray());
        assertEquals(Pkcs12DevInstallationKeyProvider.PROVIDER_ID, provider.providerId());
        assertArrayEquals(keys.getPublic().getEncoded(), provider.publicKey().getEncoded());
        String expectedSpki = ControlCenterCrypto.publicKeySpkiBase64(keys.getPublic());
        assertEquals(expectedSpki, provider.publicKeySpkiBase64());
        assertEquals(ControlCenterCrypto.fingerprint(expectedSpki), provider.fingerprint());
        byte[] message = "installation-request".getBytes(StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(provider.signingKey());
        signer.update(message);
        byte[] signature = signer.sign();
        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(keys.getPublic());
        verifier.update(message);
        assertTrue(verifier.verify(signature));
    }

    @Test
    void refusesAMissingFile() {
        assertEquals(
                "BOOTSTRAP_KEY_UNAVAILABLE",
                failure(directory.resolve("absent.p12"), PASSWORD).getMessage());
    }

    @Test
    void refusesAWrongPassword() throws Exception {
        Path file = directory.resolve("installation.p12");
        writeKeystore(file, keyPair(), PASSWORD.toCharArray());
        assertEquals(
                "BOOTSTRAP_KEY_UNAVAILABLE", failure(file, "wrong-password").getMessage());
    }

    @Test
    void refusesAMissingAliasOrPublicEntry() throws Exception {
        Path missingAlias = directory.resolve("missing-alias.p12");
        writeKeystore(missingAlias, keyPair(), PASSWORD.toCharArray());
        assertThrows(
                IllegalStateException.class,
                () -> Pkcs12DevInstallationKeyProvider.load(missingAlias, "other-alias", PASSWORD.toCharArray()));
        Path missingPublic = directory.resolve("missing-public.p12");
        KeyStore keystore = KeyStore.getInstance("PKCS12");
        keystore.load(null, null);
        keystore.setEntry(
                ALIAS,
                new KeyStore.SecretKeyEntry(
                        new SecretKeySpec(keyPair().getPrivate().getEncoded(), "Ed25519")),
                new KeyStore.PasswordProtection(PASSWORD.toCharArray()));
        try (OutputStream output = Files.newOutputStream(missingPublic)) {
            keystore.store(output, PASSWORD.toCharArray());
        }
        assertEquals(
                "BOOTSTRAP_KEY_UNAVAILABLE", failure(missingPublic, PASSWORD).getMessage());
    }

    @Test
    void refusesAMismatchedKeyPair() throws Exception {
        Path file = directory.resolve("mismatched.p12");
        KeyPair privatePair = keyPair();
        KeyPair publicPair = keyPair();
        writeRawKeystore(
                file,
                privatePair.getPrivate().getEncoded(),
                publicPair.getPublic().getEncoded());
        assertEquals("BOOTSTRAP_KEY_UNAVAILABLE", failure(file, PASSWORD).getMessage());
    }

    @Test
    void refusesCorruptKeyMaterial() throws Exception {
        Path file = directory.resolve("corrupt.p12");
        writeRawKeystore(
                file,
                "not-a-private-key".getBytes(StandardCharsets.UTF_8),
                "not-a-public-key".getBytes(StandardCharsets.UTF_8));
        assertEquals("BOOTSTRAP_KEY_UNAVAILABLE", failure(file, PASSWORD).getMessage());
    }

    @Test
    void factoryCreatesTheConfiguredProviderAndRefusesMissingSettings() throws Exception {
        Path file = directory.resolve("installation.p12");
        KeyPair keys = keyPair();
        writeKeystore(file, keys, PASSWORD.toCharArray());
        Map<String, String> values = new HashMap<>();
        values.put(BootstrapSettings.BASE_URL_ENV, "https://control.example.test");
        values.put(BootstrapSettings.INSTALLATION_ID_ENV, "installation-1");
        values.put(BootstrapSettings.INSTANCE_ID_ENV, "instance-1");
        values.put(BootstrapSettings.CUSTOMER_ID_ENV, "customer-1");
        values.put(BootstrapSettings.EDITION_ENV, "pro");
        values.put(BootstrapSettings.ENVIRONMENT_ENV, "production");
        values.put(
                BootstrapSettings.CACHE_PATH_ENV,
                directory.resolve("cache.json").toString());
        values.put(BootstrapSettings.KEY_PROVIDER_ENV, "pkcs12-dev");
        values.put(BootstrapSettings.KEYSTORE_PATH_ENV, file.toString());
        values.put(BootstrapSettings.KEYSTORE_PASSWORD_ENV, PASSWORD);
        InstallationKeyProvider provider = InstallationKeyProviders.create(BootstrapSettings.from(values));
        assertEquals(Pkcs12DevInstallationKeyProvider.PROVIDER_ID, provider.providerId());
        assertEquals(
                ControlCenterCrypto.fingerprint(ControlCenterCrypto.publicKeySpkiBase64(keys.getPublic())),
                provider.fingerprint());
        IllegalStateException missing =
                assertThrows(IllegalStateException.class, () -> InstallationKeyProviders.create(null));
        assertEquals("BOOTSTRAP_KEY_UNAVAILABLE", missing.getMessage());
    }

    @Test
    void refusalsNeverEchoThePasswordOrPath() throws Exception {
        Path file = directory.resolve("installation.p12");
        writeKeystore(file, keyPair(), PASSWORD.toCharArray());
        IllegalStateException wrongPassword = failure(file, "very-private-wrong-password");
        assertEquals("BOOTSTRAP_KEY_UNAVAILABLE", wrongPassword.getMessage());
        assertFalse(wrongPassword.getMessage().contains("very-private-wrong-password"));
        assertFalse(wrongPassword.getMessage().contains(file.getFileName().toString()));
    }

    private static IllegalStateException failure(Path file, String password) {
        return assertThrows(
                IllegalStateException.class,
                () -> Pkcs12DevInstallationKeyProvider.load(file, ALIAS, password.toCharArray()));
    }
}
