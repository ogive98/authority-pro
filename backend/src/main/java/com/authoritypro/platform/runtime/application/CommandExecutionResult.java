package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.CommandResult;

/** Minimal committed command result; never contains the sensitive request or response body. */
public record CommandExecutionResult(String resultReference, long resultRevision, boolean replayed) {
    public CommandExecutionResult {
        new CommandResult(resultReference, resultRevision);
    }
}
