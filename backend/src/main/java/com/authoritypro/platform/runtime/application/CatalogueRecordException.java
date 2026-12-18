package com.authoritypro.platform.runtime.application;

/** Bounded rejection reason of the catalogue record dialect; never carries record content. */
public final class CatalogueRecordException extends RuntimeException {

    public enum Code {
        INVALID_RECORD,
        RECORD_OVERSIZED,
        MALFORMED_JSON,
        PROHIBITED_CONTENT,
        UNKNOWN_FIELD,
        MISSING_FIELD,
        DIALECT_VERSION_UNSUPPORTED,
        INVALID_IDENTIFIER,
        INVALID_VERSION,
        INVALID_ENUM,
        INVALID_FIELD,
        INVALID_PERMISSION_ID,
        EXISTANT_WITHOUT_EVIDENCE,
        UNKNOWN_EXTENSION_FAMILY,
        INVALID_BLOCK,
        SELF_DEPENDENCY,
        LIFECYCLE_STATE_CONFLICT,
        MUTATION_PERMISSION_REQUIRED,
        MUTATION_AUDIT_REQUIRED
    }

    private final Code code;
    private final String descriptor;

    public CatalogueRecordException(Code code, String descriptor) {
        super(code.name());
        this.code = code;
        this.descriptor = descriptor;
    }

    public Code code() {
        return code;
    }

    /** Compiled resource name only; never an absolute path or record content. */
    public String descriptor() {
        return descriptor;
    }
}
