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
        List<String> requiredPermissions) {

    public CatalogueRecord {
        evidence = List.copyOf(evidence);
        requiredPermissions = List.copyOf(requiredPermissions);
    }
}
