package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.ContractContext;
import com.authoritypro.platform.runtime.domain.ContractDescriptor;
import com.authoritypro.platform.runtime.domain.ContractEngineException;
import com.authoritypro.platform.runtime.domain.ContractKind;
import com.authoritypro.platform.runtime.domain.ContractRules;

/**
 * Guarded entry point for direct typed calls. It runs before any provider handler and never
 * resolves a contract by name or reflection; runtime-owned catalogue metadata stays separate.
 */
public final class ContractBoundary {
    private ContractBoundary() {}

    public static <P extends ContractPayload, R extends ContractResult> R command(
            ContractContext context, String requiredPermission, TypedCommand<P, R> command, P payload) {
        ContractContext verified = requireContext(context);
        if (command == null) {
            throw ContractRules.invalid();
        }
        requireKind(command.descriptor(), ContractKind.COMMAND);
        if (payload == null) {
            throw ContractRules.invalid();
        }
        verified.requirePermission(requiredPermission);
        return command.execute(verified, payload);
    }

    public static <P extends ContractPayload, R extends ContractResult> R query(
            ContractContext context, String requiredPermission, TypedQuery<P, R> query, P payload) {
        ContractContext verified = requireContext(context);
        if (query == null) {
            throw ContractRules.invalid();
        }
        requireKind(query.descriptor(), ContractKind.QUERY);
        if (payload == null) {
            throw ContractRules.invalid();
        }
        verified.requirePermission(requiredPermission);
        return query.read(verified, payload);
    }

    private static ContractContext requireContext(ContractContext context) {
        if (context == null) {
            throw new ContractEngineException(ContractEngineException.Code.SCOPE_MISSING);
        }
        return context;
    }

    private static void requireKind(ContractDescriptor descriptor, ContractKind expected) {
        if (descriptor == null || descriptor.kind() != expected) {
            throw new ContractEngineException(ContractEngineException.Code.KIND_MISMATCH);
        }
    }
}
