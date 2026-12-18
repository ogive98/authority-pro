package com.authoritypro.platform.runtime.infrastructure.registry;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.CapabilityRegistryAssembler;
import com.authoritypro.platform.runtime.application.CatalogueRecordValidator;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Discovers compiled first-party catalogue records from the packaged classpath and hands them, with
 * the compiled module catalogue, to the single registry writer. A record defect is a per-record
 * rejection; an unreadable resource set makes the whole registry unavailable; no partial or
 * permissive fallback exists.
 */
public final class ClasspathCapabilityRegistryLoader {
    static final String LOCATION = "classpath*:authority-pro/catalogue-records/*.json";

    private final String location;

    public ClasspathCapabilityRegistryLoader() {
        this(LOCATION);
    }

    public ClasspathCapabilityRegistryLoader(String location) {
        this.location = location;
    }

    public CapabilityRegistry load(ModuleCatalogue modules) {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver(
                            ClasspathCapabilityRegistryLoader.class.getClassLoader())
                    .getResources(location);
            Map<String, byte[]> descriptors = new TreeMap<>();
            for (Resource resource : resources) {
                descriptors.put(resource.getFilename(), readBounded(resource));
            }
            JsonMapper mapper = JsonMapper.builder()
                    .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                    .build();
            return new CapabilityRegistryAssembler().assemble(descriptors, modules, mapper);
        } catch (IOException | RuntimeException unreadable) {
            return CapabilityRegistry.unavailable("DESCRIPTORS_UNREADABLE");
        }
    }

    private static byte[] readBounded(Resource resource) throws IOException {
        try (InputStream input = resource.getInputStream()) {
            return input.readNBytes(CatalogueRecordValidator.MAX_RECORD_BYTES + 1);
        }
    }
}
