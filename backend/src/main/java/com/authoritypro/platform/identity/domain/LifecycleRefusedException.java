package com.authoritypro.platform.identity.domain;

/** Opaque lifecycle refusal: no detail about the account, the operator or the failing step is exposed. */
public final class LifecycleRefusedException extends RuntimeException {
    public LifecycleRefusedException() {
        super("LIFECYCLE_REFUSED");
    }
}
