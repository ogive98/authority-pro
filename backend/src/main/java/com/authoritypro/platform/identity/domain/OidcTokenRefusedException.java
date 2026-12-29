package com.authoritypro.platform.identity.domain;

/** Raised when a token or one of its claims fails verification; carries no provider data. */
public final class OidcTokenRefusedException extends RuntimeException {
    public OidcTokenRefusedException() {
        super("OIDC_TOKEN_INVALID", null, false, false);
    }
}
