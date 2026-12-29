package com.authoritypro.platform.identity.application;

/** Best-effort revocation of a federated session grant when the local session ends. */
public interface FederatedSessionRevoker {
    void revoke(String refreshToken);
}
