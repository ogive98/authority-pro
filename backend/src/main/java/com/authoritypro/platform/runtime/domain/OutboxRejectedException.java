package com.authoritypro.platform.runtime.domain;

public final class OutboxRejectedException extends RuntimeException {
    private final OutboxErrorCode code;

    public OutboxRejectedException(OutboxErrorCode code) {
        super(code.name());
        this.code = code;
    }

    public OutboxRejectedException(OutboxErrorCode code, Throwable cause) {
        super(code.name(), cause);
        this.code = code;
    }

    public OutboxErrorCode code() {
        return code;
    }
}
