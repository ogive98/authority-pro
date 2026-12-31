package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.ContractContext;
import com.authoritypro.platform.runtime.domain.ContractDescriptor;

/** Direct typed read API: no domain mutation and no hidden event publication. */
public interface TypedQuery<P extends ContractPayload, R extends ContractResult> {
    ContractDescriptor descriptor();

    R read(ContractContext context, P payload);
}
