package com.authoritypro.platform.identity.infrastructure.http;

/** HttpSession attribute names owned by the federated sign-in flow. */
public final class OidcSessionAttributes {
    public static final String PENDING = "authority.oidc.pending";
    public static final String REFRESH_TOKEN = "authority.oidc.refreshToken";

    private OidcSessionAttributes() {}
}
