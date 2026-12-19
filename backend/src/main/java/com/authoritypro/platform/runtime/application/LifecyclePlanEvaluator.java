package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.application.CapabilityRegistry.CapabilityEntry;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Read-only evaluation of a metadata lifecycle transition plan over a registered capability. The
 * closed transition table covers the nine dialect states; a transition is a metadata decision only
 * and never mutates a record, deletes data, reverses a migration, activates a path or grants
 * anything. Guards and evidence are checked for bounded presence and shape, never executed.
 */
public final class LifecyclePlanEvaluator {
    public static final String INVALID_RECORD = "INVALID_RECORD";
    public static final String MISSING_FIELD = "MISSING_FIELD";
    public static final String INVALID_IDENTIFIER = "INVALID_IDENTIFIER";
    public static final String INVALID_ENUM = "INVALID_ENUM";
    public static final String INVALID_TRANSITION = "INVALID_TRANSITION";
    public static final String GUARD_REQUIRED = "GUARD_REQUIRED";
    public static final String EVIDENCE_REQUIRED = "EVIDENCE_REQUIRED";
    public static final String INVALID_REFERENCE = "INVALID_REFERENCE";
    public static final String INVALID_DATE = "INVALID_DATE";
    public static final String LIFECYCLE_STATE_CONFLICT = "LIFECYCLE_STATE_CONFLICT";
    public static final String CAPABILITY_UNKNOWN = "CAPABILITY_UNKNOWN";

    private static final int MAX_REFERENCE = 256;
    private static final Pattern CATALOGUE_ID = Pattern.compile(
            "^authority\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$");
    private static final Pattern REFERENCE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:/@-]*$");
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Set<String> STATES = Set.copyOf(CatalogueRecordValidator.LIFECYCLE_STATES);
    private static final Map<String, Set<String>> TRANSITIONS = transitions();

    private static Map<String, Set<String>> transitions() {
        Map<String, Set<String>> table = new LinkedHashMap<>();
        table.put("Draft", Set.of("Validated", "Archived"));
        table.put("Validated", Set.of("Approved", "Draft", "Archived"));
        table.put("Approved", Set.of("Available", "Disabled", "Archived"));
        table.put("Available", Set.of("Enabled", "Disabled", "Deprecated", "Archived"));
        table.put("Enabled", Set.of("Disabled", "Deprecated"));
        table.put("Disabled", Set.of("Enabled", "Available", "Deprecated", "Retired", "Archived"));
        table.put("Deprecated", Set.of("Retired", "Archived"));
        table.put("Retired", Set.of("Archived"));
        table.put("Archived", Set.of());
        return Collections.unmodifiableMap(table);
    }

    public static boolean allowedTransition(String fromState, String toState) {
        if (fromState == null || toState == null) return false;
        return TRANSITIONS.getOrDefault(fromState, Set.of()).contains(toState);
    }

    public static List<String> allowedTargets(String fromState) {
        if (fromState == null) return List.of();
        return List.copyOf(new TreeSet<>(TRANSITIONS.getOrDefault(fromState, Set.of())));
    }

    public LifecycleEvaluation evaluate(CapabilityRegistry registry, LifecycleTransitionRequest request) {
        if (request == null) {
            return new LifecycleEvaluation(null, null, null, false, List.of(INVALID_RECORD));
        }
        if (registry == null || !registry.available()) {
            String reason = registry == null ? CapabilityReadModel.REGISTRY_UNAVAILABLE : registry.unavailableReason();
            return new LifecycleEvaluation(
                    request.componentId(), request.fromState(), request.toState(), false, List.of(reason));
        }
        Set<String> codes = new LinkedHashSet<>();
        validateShape(request, codes);
        if (codes.isEmpty()) {
            CapabilityEntry entry = null;
            for (CapabilityEntry candidate : registry.capabilities()) {
                if (candidate.catalogueId().equals(request.componentId())) {
                    entry = candidate;
                    break;
                }
            }
            if (entry == null) {
                codes.add(CAPABILITY_UNKNOWN);
            } else if (!entry.lifecycleState().equals(request.fromState())) {
                codes.add(LIFECYCLE_STATE_CONFLICT);
            } else if (!allowedTransition(request.fromState(), request.toState())) {
                codes.add(INVALID_TRANSITION);
            }
        }
        List<String> ordered = List.copyOf(codes);
        return new LifecycleEvaluation(
                request.componentId(), request.fromState(), request.toState(), ordered.isEmpty(), ordered);
    }

    private static void validateShape(LifecycleTransitionRequest request, Set<String> codes) {
        if (request.componentId() == null) {
            codes.add(MISSING_FIELD);
        } else if (!catalogueId(request.componentId())) {
            codes.add(INVALID_IDENTIFIER);
        }
        if (request.fromState() == null || request.toState() == null) {
            codes.add(MISSING_FIELD);
        } else if (!STATES.contains(request.fromState()) || !STATES.contains(request.toState())) {
            codes.add(INVALID_ENUM);
        } else if (request.fromState().equals(request.toState())) {
            codes.add(INVALID_TRANSITION);
        }
        checkReferences(request.guardRefs(), GUARD_REQUIRED, codes);
        checkReferences(request.evidenceRefs(), EVIDENCE_REQUIRED, codes);
        if (request.ownerApprovalRef() == null) {
            codes.add(MISSING_FIELD);
        } else if (!reference(request.ownerApprovalRef())) {
            codes.add(INVALID_REFERENCE);
        }
        if (request.plannedAt() == null) {
            codes.add(MISSING_FIELD);
        } else if (!date(request.plannedAt())) {
            codes.add(INVALID_DATE);
        }
    }

    private static void checkReferences(List<String> refs, String emptyCode, Set<String> codes) {
        if (refs == null) {
            codes.add(MISSING_FIELD);
            return;
        }
        if (refs.isEmpty()) {
            codes.add(emptyCode);
            return;
        }
        for (String ref : refs) {
            if (!reference(ref)) {
                codes.add(INVALID_REFERENCE);
                return;
            }
        }
    }

    private static boolean reference(String value) {
        return value != null
                && !value.isEmpty()
                && value.length() <= MAX_REFERENCE
                && REFERENCE.matcher(value).matches();
    }

    private static boolean date(String value) {
        if (!DATE.matcher(value).matches()) return false;
        try {
            LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE);
            return true;
        } catch (DateTimeParseException invalid) {
            return false;
        }
    }

    private static boolean catalogueId(String value) {
        if (value == null
                || value.length() > CatalogueRecordValidator.MAX_CATALOGUE_ID_LENGTH
                || !CATALOGUE_ID.matcher(value).matches()) return false;
        String[] segments = value.split("\\.");
        int sum = 0;
        for (int index = 1; index < segments.length; index++) sum += segments[index].length();
        return sum <= CatalogueRecordValidator.SEGMENT_BUDGET;
    }

    /**
     * Transition plan request using the slice 0 record shape: component, states, guard and evidence
     * references, owner approval reference and planned date. References are opaque presence facts.
     */
    public record LifecycleTransitionRequest(
            String componentId,
            String fromState,
            String toState,
            List<String> guardRefs,
            List<String> evidenceRefs,
            String ownerApprovalRef,
            String plannedAt) {

        public LifecycleTransitionRequest {
            // Null elements are kept so validation can reject them with a code instead of throwing.
            guardRefs = guardRefs == null ? null : Collections.unmodifiableList(new ArrayList<>(guardRefs));
            evidenceRefs = evidenceRefs == null ? null : Collections.unmodifiableList(new ArrayList<>(evidenceRefs));
        }
    }

    /** Result of one plan evaluation; {@code allowed} is true only when no refusal code applies. */
    public record LifecycleEvaluation(
            String componentId, String fromState, String toState, boolean allowed, List<String> codes) {

        public LifecycleEvaluation {
            codes = List.copyOf(codes);
        }

        public boolean accepted() {
            return allowed;
        }
    }
}
