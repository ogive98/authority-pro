package com.authoritypro.platform.runtime.domain;

/** Bounded rejection reason of the contract socle; never carries payload, identity or scope data. */
public final class ContractEngineException extends RuntimeException {

    public enum Code {
        INVALID_CONTRACT,
        DUPLICATE_CONTRACT,
        UNDECLARED_PROVIDER,
        UNKNOWN_CONTRACT,
        UNSUPPORTED_VERSION,
        KIND_MISMATCH,
        DESCRIPTOR_MISMATCH,
        MISSING_IMPLEMENTATION,
        SCOPE_MISSING,
        ACTOR_MISSING,
        MEMBERSHIP_MISSING,
        PERMISSION_DENIED,
        REQUEST_ID_MISSING,
        REVISION_CONFLICT
    }

    private final Code code;

    public ContractEngineException(Code code) {
        super(code == null ? Code.INVALID_CONTRACT.name() : code.name());
        this.code = code == null ? Code.INVALID_CONTRACT : code;
    }

    public Code code() {
        return code;
    }
}
