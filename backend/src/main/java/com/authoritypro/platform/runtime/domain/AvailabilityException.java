package com.authoritypro.platform.runtime.domain;

/** Fail-closed validation error for the bounded FND-13 availability projection inputs. */
public final class AvailabilityException extends RuntimeException {
    public enum Code {
        INVALID_DECLARATION,
        INVALID_OBSERVATION,
        INVALID_QUERY,
        INVALID_PROJECTION
    }

    private final Code code;

    public AvailabilityException(Code code) {
        super((code == null ? Code.INVALID_PROJECTION : code).name());
        this.code = code == null ? Code.INVALID_PROJECTION : code;
    }

    public Code code() {
        return code;
    }
}
