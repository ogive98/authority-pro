package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.CommandIdempotencyRequest;

public interface CommandIdempotency {
    CommandExecutionResult execute(
            CommandIdempotencyRequest request, CommandAuthorization authorization, CommandEffects effects);
}
