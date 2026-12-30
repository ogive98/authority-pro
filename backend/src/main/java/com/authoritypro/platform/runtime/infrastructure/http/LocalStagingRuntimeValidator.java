package com.authoritypro.platform.runtime.infrastructure.http;

import com.authoritypro.platform.AuthorityProApplication.StagingRuntimeSettings;
import com.authoritypro.platform.AuthorityProApplication.StagingRuntimeValidator;
import com.authoritypro.platform.runtime.domain.OutboxRejectedException;
import com.authoritypro.platform.runtime.domain.OutboxRules;

public final class LocalStagingRuntimeValidator implements StagingRuntimeValidator {
    @Override
    public StagingRuntimeSettings validate(String publicUrl, String trustedProxies, String workerId) {
        ProductionHttpProfile profile;
        try {
            profile = ProductionHttpProfile.validate(publicUrl, trustedProxies);
        } catch (IllegalStateException failure) {
            String message = failure.getMessage();
            throw new IllegalArgumentException(message == null ? "PRODUCTION_HTTPS_URL_REQUIRED" : message);
        }
        String checkedWorker;
        try {
            checkedWorker = OutboxRules.requireWorkerId(workerId);
        } catch (OutboxRejectedException failure) {
            throw new IllegalArgumentException("STAGING_WORKER_ID_INVALID");
        }
        return new StagingRuntimeSettings(profile.publicUrl(), profile.trustedProxies(), checkedWorker);
    }
}
