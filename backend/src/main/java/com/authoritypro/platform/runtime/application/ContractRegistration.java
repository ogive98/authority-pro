package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.ContractDescriptor;
import com.authoritypro.platform.runtime.domain.ContractEngineException;
import com.authoritypro.platform.runtime.domain.ContractKind;
import com.authoritypro.platform.runtime.domain.ContractRules;

/** One declared contract version paired with exactly one typed implementation. */
public sealed interface ContractRegistration permits ContractRegistration.Command, ContractRegistration.Query {
    ContractDescriptor descriptor();

    record Command<P extends ContractPayload, R extends ContractResult>(
            ContractDescriptor descriptor, TypedCommand<P, R> implementation) implements ContractRegistration {
        public Command {
            if (descriptor == null) {
                throw ContractRules.invalid();
            }
            if (descriptor.kind() != ContractKind.COMMAND) {
                throw new ContractEngineException(ContractEngineException.Code.KIND_MISMATCH);
            }
            if (implementation == null) {
                throw new ContractEngineException(ContractEngineException.Code.MISSING_IMPLEMENTATION);
            }
            if (!descriptor.equals(implementation.descriptor())) {
                throw new ContractEngineException(ContractEngineException.Code.DESCRIPTOR_MISMATCH);
            }
        }
    }

    record Query<P extends ContractPayload, R extends ContractResult>(
            ContractDescriptor descriptor, TypedQuery<P, R> implementation) implements ContractRegistration {
        public Query {
            if (descriptor == null) {
                throw ContractRules.invalid();
            }
            if (descriptor.kind() != ContractKind.QUERY) {
                throw new ContractEngineException(ContractEngineException.Code.KIND_MISMATCH);
            }
            if (implementation == null) {
                throw new ContractEngineException(ContractEngineException.Code.MISSING_IMPLEMENTATION);
            }
            if (!descriptor.equals(implementation.descriptor())) {
                throw new ContractEngineException(ContractEngineException.Code.DESCRIPTOR_MISMATCH);
            }
        }
    }
}
