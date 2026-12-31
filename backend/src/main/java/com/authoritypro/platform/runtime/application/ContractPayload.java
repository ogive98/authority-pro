package com.authoritypro.platform.runtime.application;

/**
 * Marker for provider-owned immutable request payload records. Payloads are bounded and
 * allowlisted; they never expose entities, repositories, mutable internal objects or framework
 * authentication/session types.
 */
public interface ContractPayload {}
