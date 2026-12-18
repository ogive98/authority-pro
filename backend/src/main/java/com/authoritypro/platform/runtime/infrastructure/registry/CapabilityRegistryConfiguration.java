package com.authoritypro.platform.runtime.infrastructure.registry;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Startup wiring of the single capability registry writer; no HTTP endpoint and no grant. */
@Configuration(proxyBeanMethods = false)
public class CapabilityRegistryConfiguration {

    @Bean
    CapabilityRegistry capabilityRegistry(ModuleCatalogue compiledModuleCatalogue) {
        return new ClasspathCapabilityRegistryLoader().load(compiledModuleCatalogue);
    }
}
