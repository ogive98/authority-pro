package com.authoritypro.platform.identity.infrastructure.oidc;

import com.authoritypro.platform.AuthorityProApplication.StagingOidcValidator;
import com.authoritypro.platform.identity.application.OidcSettings;
import java.util.Map;

public final class LocalOidcSettingsValidator implements StagingOidcValidator {
    @Override
    public void validate(Map<String, String> environment) {
        OidcSettings.from(environment);
    }
}
