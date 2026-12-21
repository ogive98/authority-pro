package com.authoritypro.platform.runtime.infrastructure.registry;

import com.authoritypro.platform.runtime.application.CatalogueRecordValidator;
import com.authoritypro.platform.runtime.application.CompatibilityTupleAssembler;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRegistry;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Discovers compiled compatibility tuple records from the packaged classpath and hands them to the
 * single tuple registry writer. A record defect is a per-record rejection; an unreadable resource
 * set makes the whole tuple registry unavailable; no partial or permissive fallback exists. No
 * tuple resource is packaged, so the packaged scan stays available and empty.
 */
public final class ClasspathCompatibilityTupleLoader {
    static final String LOCATION = "classpath*:authority-pro/compatibility-tuples/*.json";
    public static final String TUPLES_UNREADABLE = "TUPLES_UNREADABLE";

    private final String location;

    public ClasspathCompatibilityTupleLoader() {
        this(LOCATION);
    }

    public ClasspathCompatibilityTupleLoader(String location) {
        this.location = location;
    }

    public CompatibilityTupleRegistry load() {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver(
                            ClasspathCompatibilityTupleLoader.class.getClassLoader())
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
                    .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .build();
            return new CompatibilityTupleAssembler().assemble(descriptors, mapper);
        } catch (IOException | RuntimeException unreadable) {
            return CompatibilityTupleRegistry.unavailable(TUPLES_UNREADABLE);
        }
    }

    private static byte[] readBounded(Resource resource) throws IOException {
        try (InputStream input = resource.getInputStream()) {
            return input.readNBytes(CatalogueRecordValidator.MAX_RECORD_BYTES + 1);
        }
    }
}
