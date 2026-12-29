package com.authoritypro.platform.identity.application;

import java.net.URI;

/** Outbound port to the configured OIDC provider; the adapter owns discovery and HTTP. */
public interface OidcProvider {
    record VerifiedIdentity(String subject, String email, String name, String refreshToken) {}

    URI authorizationUri(String state, String nonce, String codeChallenge);

    VerifiedIdentity exchangeCode(String code, String codeVerifier, String redirectUri, String expectedNonce);

    void revoke(String refreshToken);
}
