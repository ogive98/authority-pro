package com.authoritypro.platform.runtime.infrastructure.bootstrap;

/** Resolves the configured installation key provider; unknown providers fail closed. */
public final class InstallationKeyProviders {
    private InstallationKeyProviders() {}

    public static InstallationKeyProvider create(BootstrapSettings settings) {
        if (settings != null && Pkcs12DevInstallationKeyProvider.PROVIDER_ID.equals(settings.keyProvider())) {
            return Pkcs12DevInstallationKeyProvider.load(
                    settings.keystorePath(), settings.keyAlias(), settings.keystorePassword());
        }
        throw new IllegalStateException("BOOTSTRAP_KEY_UNAVAILABLE");
    }
}
