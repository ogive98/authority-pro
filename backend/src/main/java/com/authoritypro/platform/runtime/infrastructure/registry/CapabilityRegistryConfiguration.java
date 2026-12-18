package com.authoritypro.platform.runtime.infrastructure.registry;

import com.authoritypro.platform.runtime.application.CapabilityReadModel;
import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Startup wiring of the single capability registry writer and its internal read-only query port;
 * no HTTP endpoint, no health indicator and no grant.
 */
@Configuration(proxyBeanMethods = false)
public class CapabilityRegistryConfiguration {

    @Bean
    CapabilityRegistry capabilityRegistry(ModuleCatalogue compiledModuleCatalogue) {
        return new ClasspathCapabilityRegistryLoader().load(compiledModuleCatalogue);
    }

    @Bean
    CapabilityReadModel capabilityReadModel(
            CapabilityRegistry capabilityRegistry, ModuleCatalogue compiledModuleCatalogue) {
        return new CapabilityReadModel(capabilityRegistry, compiledModuleCatalogue);
    }
}
