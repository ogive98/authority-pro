package com.authoritypro.controlcenter;

import java.util.Set;

public final class ControlCenterProtocol {
    public static final String BOOTSTRAP_PATH = "/control/v1/installations/current/bootstrap";
    public static final String KEYS_HISTORY_PATH = "/control/v1/keys/history";
    public static final String ENROLL_PATH = "/control/v1/installations/enroll";
    public static final int CACHE_VERSION = 1;
    public static final String ISSUER = "authority-control-center";
    public static final Set<String> PURGE_CODES = Set.of(
            "CC.INSTALLATION_REVOKED", "CC.INSTALLATION_UNKNOWN", "CC.INSTANCE_INACTIVE", "CC.CUSTOMER_INACTIVE");
    public static final Set<String> TRUST_ANCHOR_STATUSES = Set.of("ACTIVE", "RETIRED");
    public static final Set<String> LICENSE_STATES = Set.of("ACTIVE", "GRACE", "EXPIRED", "REVOKED", "NONE");
    public static final Set<String> ENTITLEMENT_STATES = Set.of("ACTIVE", "SCHEDULED", "EXPIRED", "REVOKED", "NONE");

    private ControlCenterProtocol() {}
}
