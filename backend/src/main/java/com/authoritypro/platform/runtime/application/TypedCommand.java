package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.ContractContext;
import com.authoritypro.platform.runtime.domain.ContractDescriptor;

/** Direct typed command API: the provider owns the implementation and compatibility policy. */
public interface TypedCommand<P extends ContractPayload, R extends ContractResult> {
    ContractDescriptor descriptor();

    R execute(ContractContext context, P payload);
}
