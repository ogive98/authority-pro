package com.authoritypro.platform.runtime.infrastructure.registry;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.CapabilityRegistryAssembler;
import com.authoritypro.platform.runtime.application.CatalogueRecordValidator;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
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
            Map<String, List<Resource>> byName = new TreeMap<>();
            for (Resource resource : resources) {
                byName.computeIfAbsent(resource.getFilename(), ignored -> new ArrayList<>())
                        .add(resource);
            }
            Map<String, byte[]> descriptors = new TreeMap<>();
            for (Map.Entry<String, List<Resource>> named : byName.entrySet()) {
                List<Resource> group = named.getValue();
                if (group.size() == 1) {
                    descriptors.put(named.getKey(), readBounded(group.getFirst()));
                } else {
                    // Same file name in two places: keep every resource keyed by URL so none hides another.
                    for (Resource resource : group) {
                        descriptors.put(resource.getURL().toString(), readBounded(resource));
                    }
                }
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
