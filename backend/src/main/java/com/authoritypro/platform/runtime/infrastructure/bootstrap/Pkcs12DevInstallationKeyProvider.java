package com.authoritypro.platform.runtime.infrastructure.bootstrap;

import com.authoritypro.controlcenter.ControlCenterCrypto;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.EdECPrivateKey;
import java.security.interfaces.EdECPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import javax.crypto.SecretKey;

/**
 * Development-only installation key provider backed by a password-protected PKCS#12 keystore.
 * Two secret entries hold the raw PKCS#8 private key (alias) and SPKI public key (alias.public).
 * This is the owner-approved development fallback of ADR-0038; it is never a production keystore.
 */
public final class Pkcs12DevInstallationKeyProvider implements InstallationKeyProvider {
    public static final String PROVIDER_ID = "pkcs12-dev";
    private static final String PUBLIC_SUFFIX = ".public";
    private static final byte[] KEY_CHECK = "authority-pro-bootstrap-key-check".getBytes(StandardCharsets.UTF_8);

    private final PublicKey publicKey;
    private final PrivateKey signingKey;

    private Pkcs12DevInstallationKeyProvider(PublicKey publicKey, PrivateKey signingKey) {
        this.publicKey = publicKey;
        this.signingKey = signingKey;
    }

    public static Pkcs12DevInstallationKeyProvider load(Path keystorePath, String alias, char[] password) {
        if (keystorePath == null || alias == null || password == null || password.length == 0) throw unavailable();
        char[] copy = password.clone();
        try {
            KeyStore keystore = KeyStore.getInstance("PKCS12");
            try (InputStream input = Files.newInputStream(keystorePath)) {
                keystore.load(input, copy);
            }
            byte[] privateBytes = readSecret(keystore, alias, copy);
            byte[] publicBytes = readSecret(keystore, alias + PUBLIC_SUFFIX, copy);
            KeyFactory factory = KeyFactory.getInstance(ControlCenterCrypto.ALGORITHM);
            PrivateKey privateKey = factory.generatePrivate(new PKCS8EncodedKeySpec(privateBytes));
            PublicKey publicKey = factory.generatePublic(new X509EncodedKeySpec(publicBytes));
            if (!(privateKey instanceof EdECPrivateKey) || !(publicKey instanceof EdECPublicKey)) throw unavailable();
            verifyPair(privateKey, publicKey);
            return new Pkcs12DevInstallationKeyProvider(publicKey, privateKey);
        } catch (GeneralSecurityException | IOException | RuntimeException invalid) {
            throw unavailable();
        } finally {
            Arrays.fill(copy, '\0');
        }
    }

    @Override
    public String providerId() {
        return PROVIDER_ID;
    }

    @Override
    public PublicKey publicKey() {
        return publicKey;
    }

    @Override
    public PrivateKey signingKey() {
        return signingKey;
    }

    @Override
    public String toString() {
        return "Pkcs12DevInstallationKeyProvider[providerId=" + PROVIDER_ID + ", fingerprint=" + fingerprint() + "]";
    }

    private static byte[] readSecret(KeyStore keystore, String alias, char[] password) throws GeneralSecurityException {
        Key key = keystore.getKey(alias, password);
        if (!(key instanceof SecretKey)) throw unavailable();
        byte[] encoded = key.getEncoded();
        if (encoded == null || encoded.length == 0) throw unavailable();
        return encoded;
    }

    private static void verifyPair(PrivateKey privateKey, PublicKey publicKey) throws GeneralSecurityException {
        Signature signer = Signature.getInstance(ControlCenterCrypto.ALGORITHM);
        signer.initSign(privateKey);
        signer.update(KEY_CHECK);
        byte[] signature = signer.sign();
        Signature verifier = Signature.getInstance(ControlCenterCrypto.ALGORITHM);
        verifier.initVerify(publicKey);
        verifier.update(KEY_CHECK);
        if (!verifier.verify(signature)) throw unavailable();
    }

    private static IllegalStateException unavailable() {
        return new IllegalStateException("BOOTSTRAP_KEY_UNAVAILABLE");
    }
}
