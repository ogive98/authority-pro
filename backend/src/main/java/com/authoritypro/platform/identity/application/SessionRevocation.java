package com.authoritypro.platform.identity.application;

/** Ends every session of one authenticated user except the caller's own session. */
public interface SessionRevocation {
    int revokeOthers(String userId, String currentSessionId);
}
