package com.authoritypro.platform.identity.domain;

/** Opaque reset refusal: no detail about the account, the operator or the failing step is exposed. */
public final class PasswordResetRefusedException extends RuntimeException {
    public PasswordResetRefusedException() {
        super("PASSWORD_RESET_REFUSED");
    }
}
