package com.authoritypro.release;

/** Bounded refusal reason of the release verification gate; never carries record content. */
public final class ReleaseGateException extends RuntimeException {

    private final String code;

    public ReleaseGateException(String code) {
        super(code);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
