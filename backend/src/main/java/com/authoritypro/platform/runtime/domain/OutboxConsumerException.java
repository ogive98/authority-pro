package com.authoritypro.platform.runtime.domain;

/** Deterministic consumer contract failure: the dispatcher parks without burning retry attempts. */
public final class OutboxConsumerException extends RuntimeException {
    private final String errorCode;

    public OutboxConsumerException(String errorCode) {
        super(OutboxRules.requireErrorCode(errorCode));
        this.errorCode = errorCode;
    }

    public OutboxConsumerException(String errorCode, Throwable cause) {
        super(OutboxRules.requireErrorCode(errorCode), cause);
        this.errorCode = errorCode;
    }

    public String errorCode() {
        return errorCode;
    }
}
