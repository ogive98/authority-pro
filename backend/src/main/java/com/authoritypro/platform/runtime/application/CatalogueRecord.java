package com.authoritypro.platform.runtime.application;

import java.util.List;

/**
 * Validated declaration of the closed catalogue record dialect {@code authority-catalogue-record}
 * {@code 0.1.0}. A record states what a component declares; it never grants a permission, proves an
 * implementation or authorizes execution.
 */
public record CatalogueRecord(
        String catalogueVersion,
        String id,
        String technicalName,
        String displayName,
        String description,
        String publisher,
        String owner,
        String domain,
        String componentType,
        String family,
        String version,
        String contractVersion,
        String status,
        String lifecycleState,
        List<String> evidence,
        List<String> requiredPermissions,
        DependencyFacts dependency) {

    public CatalogueRecord {
        evidence = List.copyOf(evidence);
        requiredPermissions = List.copyOf(requiredPermissions);
        dependency = dependency == null ? DependencyFacts.empty() : dependency;
    }

    /** Bounded dependency facts retained from {@code extensions.dependency}; facts only. */
    public record DependencyFacts(
            List<DependencyRef> requiredCapabilities,
            List<DependencyRef> optionalCapabilities,
            List<DependencyRef> requiredModules,
            List<DependencyRef> platformVersions,
            List<DependencyRef> incompatibilities,
            List<String> constraints,
            String resolutionPolicy) {

        public DependencyFacts {
            requiredCapabilities = List.copyOf(requiredCapabilities);
            optionalCapabilities = List.copyOf(optionalCapabilities);
            requiredModules = List.copyOf(requiredModules);
            platformVersions = List.copyOf(platformVersions);
            incompatibilities = List.copyOf(incompatibilities);
            constraints = List.copyOf(constraints);
        }

        public static DependencyFacts empty() {
            return new DependencyFacts(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null);
        }
    }

    /** Exact identifier and exact three-part version pair declared by a dependency fact. */
    public record DependencyRef(String id, String version) {}
}
