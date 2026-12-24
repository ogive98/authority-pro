package com.authoritypro.platform.runtime.infrastructure.observability;

import com.authoritypro.platform.runtime.domain.WorkerIdentity;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registers bounded runtime metrics and the technical worker identity. */
@Configuration(proxyBeanMethods = false)
public class RuntimeMetricsConfiguration {

    @Bean
    RuntimeMetrics runtimeMetrics(MeterRegistry registry) {
        return new RuntimeMetrics(registry);
    }

    @Bean
    WorkerIdentity runtimeWorkerIdentity(@Value("${authority.runtime.worker-id:authority-pro-local}") String workerId) {
        return WorkerIdentity.scheduler(workerId);
    }
}
