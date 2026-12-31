package com.authoritypro.platform.runtime.domain;

/** Bounded rejection reason of the configuration socle; never carries values, keys or identity data. */
public final class ConfigurationException extends RuntimeException {

    public enum Code {
        INVALID_DEFINITION,
        DUPLICATE_DEFINITION,
        UNDECLARED_OWNER,
        UNKNOWN_KEY,
        INVALID_SCOPE,
        SCOPE_DENIED,
        MISSING_VALUE,
        INVALID_VALUE,
        SECRET_VALUE_FORBIDDEN,
        SCOPE_MISSING,
        ACTOR_MISSING,
        MEMBERSHIP_MISSING,
        PERMISSION_DENIED,
        REQUEST_ID_MISSING
    }

    private final Code code;

    public ConfigurationException(Code code) {
        super(code == null ? Code.INVALID_DEFINITION.name() : code.name());
        this.code = code == null ? Code.INVALID_DEFINITION : code;
    }

    public Code code() {
        return code;
    }
}
