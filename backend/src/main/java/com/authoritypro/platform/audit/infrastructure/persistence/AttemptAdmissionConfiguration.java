package com.authoritypro.platform.audit.infrastructure.persistence;

import com.authoritypro.platform.audit.admission.AttemptAdmission;
import com.authoritypro.platform.audit.domain.FailedAttemptLimiter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** One process-wide limiter shared by every admitted denial path. */
@Configuration(proxyBeanMethods = false)
public class AttemptAdmissionConfiguration {

    @Bean
    AttemptAdmission attemptAdmission() {
        return new AttemptAdmission(new FailedAttemptLimiter(), new JdbcAuditStore());
    }
}
