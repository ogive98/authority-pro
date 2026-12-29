package com.authoritypro.platform.identity.application;

/** Transport-neutral refusals of the Control Center sign-in path; no provider payload is kept. */
public final class OidcException extends RuntimeException {
    public enum Kind {
        PENDING_EXPIRED,
        PROVIDER_REFUSED,
        PROVIDER_UNAVAILABLE,
        TOKEN_INVALID,
        ACCOUNT_UNLINKED,
        ACCOUNT_DISABLED,
        ACCOUNT_CONFLICT,
        STORE_UNAVAILABLE
    }

    private final Kind kind;

    private OidcException(Kind kind, Throwable cause) {
        super(kind.name(), cause);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    public static OidcException pendingExpired() {
        return new OidcException(Kind.PENDING_EXPIRED, null);
    }

    public static OidcException providerRefused() {
        return new OidcException(Kind.PROVIDER_REFUSED, null);
    }

    public static OidcException providerUnavailable(Throwable cause) {
        return new OidcException(Kind.PROVIDER_UNAVAILABLE, cause);
    }

    public static OidcException tokenInvalid() {
        return new OidcException(Kind.TOKEN_INVALID, null);
    }

    public static OidcException accountUnlinked() {
        return new OidcException(Kind.ACCOUNT_UNLINKED, null);
    }

    public static OidcException accountDisabled() {
        return new OidcException(Kind.ACCOUNT_DISABLED, null);
    }

    public static OidcException accountConflict() {
        return new OidcException(Kind.ACCOUNT_CONFLICT, null);
    }

    public static OidcException storeUnavailable(Throwable cause) {
        return new OidcException(Kind.STORE_UNAVAILABLE, cause);
    }
}
