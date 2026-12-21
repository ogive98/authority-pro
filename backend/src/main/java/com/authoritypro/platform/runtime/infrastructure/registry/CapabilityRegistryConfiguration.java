package com.authoritypro.platform.runtime.infrastructure.registry;

import com.authoritypro.platform.runtime.application.CapabilityReadModel;
import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRegistry;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Startup wiring of the single capability registry writer, its internal read-only query port and
 * the compatibility tuple registry; no HTTP endpoint, no health indicator and no grant.
 */
@Configuration(proxyBeanMethods = false)
public class CapabilityRegistryConfiguration {

    @Bean
    CapabilityRegistry capabilityRegistry(ModuleCatalogue compiledModuleCatalogue) {
        return new ClasspathCapabilityRegistryLoader().load(compiledModuleCatalogue);
    }

    @Bean
    CompatibilityTupleRegistry compatibilityTupleRegistry() {
        return new ClasspathCompatibilityTupleLoader().load();
    }

    @Bean
    CapabilityReadModel capabilityReadModel(
            CapabilityRegistry capabilityRegistry, ModuleCatalogue compiledModuleCatalogue) {
        return new CapabilityReadModel(capabilityRegistry, compiledModuleCatalogue);
    }
}
