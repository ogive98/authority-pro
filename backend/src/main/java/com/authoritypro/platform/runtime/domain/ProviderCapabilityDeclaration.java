package com.authoritypro.platform.runtime.domain;

import com.authoritypro.platform.runtime.domain.AvailabilityException.Code;
import java.util.List;
import java.util.Set;

/** Provider-owned capability declaration; it states what a provider offers, never that it is available. */
public record ProviderCapabilityDeclaration(
        String providerId,
        String capabilityId,
        String contractVersion,
        AvailabilityContractType contractType,
        List<String> schemaReferences,
        String moduleId,
        String moduleVersion,
        String artifactDigest,
        String supportedProfile,
        Set<String> requiredPermissions) {

    public ProviderCapabilityDeclaration {
        providerId = AvailabilityRules.requireToken(providerId, Code.INVALID_DECLARATION);
        capabilityId = AvailabilityRules.requireToken(capabilityId, Code.INVALID_DECLARATION);
        contractVersion = AvailabilityRules.requireToken(contractVersion, Code.INVALID_DECLARATION);
        if (contractType == null) {
            throw AvailabilityRules.invalid(Code.INVALID_DECLARATION);
        }
        if (schemaReferences == null) {
            throw AvailabilityRules.invalid(Code.INVALID_DECLARATION);
        }
        String[] references = schemaReferences.toArray(String[]::new);
        for (String reference : references) {
            AvailabilityRules.requireToken(reference, Code.INVALID_DECLARATION);
        }
        schemaReferences = List.of(references);
        moduleId = AvailabilityRules.requireToken(moduleId, Code.INVALID_DECLARATION);
        moduleVersion = AvailabilityRules.requireToken(moduleVersion, Code.INVALID_DECLARATION);
        artifactDigest = AvailabilityRules.requireDigest(artifactDigest, Code.INVALID_DECLARATION);
        supportedProfile = AvailabilityRules.requireToken(supportedProfile, Code.INVALID_DECLARATION);
        if (requiredPermissions == null) {
            throw AvailabilityRules.invalid(Code.INVALID_DECLARATION);
        }
        String[] permissions = requiredPermissions.toArray(String[]::new);
        for (String permission : permissions) {
            AvailabilityRules.requireToken(permission, Code.INVALID_DECLARATION);
        }
        requiredPermissions = Set.of(permissions);
    }
}
