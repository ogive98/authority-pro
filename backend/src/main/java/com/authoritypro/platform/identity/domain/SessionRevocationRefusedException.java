package com.authoritypro.platform.identity.domain;

/** Opaque revocation refusal: no detail about the account, the operator or the failing step is exposed. */
public final class SessionRevocationRefusedException extends RuntimeException {
    public SessionRevocationRefusedException() {
        super("SESSIONS_REVOKE_REFUSED");
    }
}
