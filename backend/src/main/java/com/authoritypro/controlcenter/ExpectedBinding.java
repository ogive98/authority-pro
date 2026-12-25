package com.authoritypro.controlcenter;

import java.util.Objects;

public record ExpectedBinding(
        String installationId, String instanceId, String customerId, String edition, String environment) {
    public ExpectedBinding {
        Objects.requireNonNull(installationId, "installationId");
        Objects.requireNonNull(instanceId, "instanceId");
        Objects.requireNonNull(customerId, "customerId");
        Objects.requireNonNull(edition, "edition");
        Objects.requireNonNull(environment, "environment");
    }
}
