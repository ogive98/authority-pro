package com.authoritypro.platform.runtime.application;

/**
 * Marker for provider-owned immutable result records returned by typed commands and queries. The
 * same non-leakage rules as payloads apply; no framework or mutable object is exposed.
 */
public interface ContractResult {}
