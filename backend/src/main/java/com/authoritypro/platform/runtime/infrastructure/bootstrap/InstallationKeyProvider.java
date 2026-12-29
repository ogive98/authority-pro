package com.authoritypro.platform.runtime.infrastructure.bootstrap;

import com.authoritypro.controlcenter.ControlCenterCrypto;
import java.security.PrivateKey;
import java.security.PublicKey;

/**
 * Supplies the installation signing key to the runtime bootstrap client. The private key is only
 * exposed as an opaque signing handle consumed in-process; callers must never serialize, log or
 * persist it, and must use {@link #publicKey()} or {@link #fingerprint()} for identification.
 */
public interface InstallationKeyProvider {
    String providerId();

    PublicKey publicKey();

    PrivateKey signingKey();

    default String publicKeySpkiBase64() {
        return ControlCenterCrypto.publicKeySpkiBase64(publicKey());
    }

    default String fingerprint() {
        return ControlCenterCrypto.fingerprint(publicKeySpkiBase64());
    }
}
