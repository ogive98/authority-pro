package com.authoritypro.platform.identity.infrastructure.oidc;

import com.authoritypro.platform.identity.application.FederatedIdentityStore;
import com.authoritypro.platform.identity.application.OidcLoginService;
import com.authoritypro.platform.identity.application.OidcSettings;
import com.authoritypro.platform.identity.infrastructure.persistence.JdbcFederatedIdentityStore;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import tools.jackson.databind.json.JsonMapper;

/**
 * Wires the Control Center OIDC client only when the runtime datasource is installed. The
 * settings come from the locked property source; absent properties leave federation disabled.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnBean(DataSource.class)
public class OidcFederationConfiguration {

    @Bean
    OidcSettings oidcSettings(Environment environment) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put(OidcSettings.ISSUER_ENV, environment.getProperty("authority.oidc.issuer"));
        values.put(OidcSettings.CLIENT_ID_ENV, environment.getProperty("authority.oidc.client-id"));
        values.put(OidcSettings.CLIENT_SECRET_ENV, environment.getProperty("authority.oidc.client-secret"));
        values.put(OidcSettings.CLIENT_SECRET_FILE_ENV, environment.getProperty("authority.oidc.client-secret-file"));
        values.put(OidcSettings.REDIRECT_URI_ENV, environment.getProperty("authority.oidc.redirect-uri"));
        values.put(OidcSettings.WEB_ORIGIN_ENV, environment.getProperty("authority.oidc.web-origin"));
        values.put(OidcSettings.EDITION_ENV, environment.getProperty("authority.oidc.edition"));
        values.put(OidcSettings.AUDIENCE_ENV, environment.getProperty("authority.oidc.audience"));
        return OidcSettings.from(values);
    }

    @Bean
    ControlCenterOidcProvider oidcProvider(
            OidcSettings oidcSettings, JsonMapper mapper, @Qualifier("identityClock") Clock identityClock) {
        return new ControlCenterOidcProvider(oidcSettings, mapper, identityClock);
    }

    @Bean
    FederatedIdentityStore federatedIdentityStore(DataSource dataSource) {
        return new JdbcFederatedIdentityStore(dataSource);
    }

    @Bean
    OidcLoginService oidcLoginService(
            OidcSettings oidcSettings,
            ControlCenterOidcProvider provider,
            FederatedIdentityStore store,
            @Qualifier("identityClock") Clock identityClock) {
        return new OidcLoginService(oidcSettings, provider, store, identityClock);
    }
}
