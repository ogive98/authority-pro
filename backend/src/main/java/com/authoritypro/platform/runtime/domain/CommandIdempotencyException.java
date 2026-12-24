package com.authoritypro.platform.runtime.domain;

public final class CommandIdempotencyException extends RuntimeException {
    private final IdempotencyErrorCode code;

    public CommandIdempotencyException(IdempotencyErrorCode code) {
        super(code.name());
        this.code = code;
    }

    public CommandIdempotencyException(IdempotencyErrorCode code, Throwable cause) {
        super(code.name(), cause);
        this.code = code;
    }

    public IdempotencyErrorCode code() {
        return code;
    }
}
