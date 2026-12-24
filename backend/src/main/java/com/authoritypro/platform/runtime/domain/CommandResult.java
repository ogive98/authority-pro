package com.authoritypro.platform.runtime.domain;

public record CommandResult(String resultReference, long resultRevision) {
    public CommandResult {
        CommandIdempotencyRules.requireReference(resultReference);
        if (resultRevision < 0) {
            throw CommandIdempotencyRules.invalid();
        }
    }
}
