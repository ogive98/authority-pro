package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.application.CapabilityRegistry.CapabilityEntry;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.DescriptorFamily;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.Outcome;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.RegistrationResult;
import com.authoritypro.platform.runtime.application.CatalogueRecord.DependencyFacts;
import com.authoritypro.platform.runtime.application.CatalogueRecord.DependencyRef;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Read-only, deterministic evaluation of declared dependency facts over registered capabilities.
 * Resolution policy is exact-only: no version range is solved, no live solver runs, absent optional
 * providers degrade explicitly and incompatibilities are declared facts. Nothing here grants,
 * activates, loads code or executes a handler.
 */
public final class DependencyResolver {
    public static final String DEPENDENCY_UNSATISFIED = "DEPENDENCY_UNSATISFIED";
    public static final String CONTRACT_INCOMPATIBLE = "CONTRACT_INCOMPATIBLE";
    public static final String CAPABILITY_AMBIGUOUS = "CAPABILITY_AMBIGUOUS";
    public static final String OWNERSHIP_CONFLICT = "OWNERSHIP_CONFLICT";
    public static final String DEPENDENCY_CYCLE = "DEPENDENCY_CYCLE";

    public DependencyResolution resolve(CapabilityRegistry registry, ModuleCatalogue modules) {
        if (registry == null || !registry.available()) {
            return DependencyResolution.unavailable(
                    registry == null ? CapabilityReadModel.REGISTRY_UNAVAILABLE : registry.unavailableReason());
        }
        if (modules == null || !modules.available()) {
            return DependencyResolution.unavailable("MODULE_CATALOGUE_UNAVAILABLE");
        }
        Map<String, CapabilityEntry> registered = new TreeMap<>();
        for (CapabilityEntry entry : registry.capabilities()) registered.put(entry.catalogueId(), entry);
        Map<String, Set<String>> duplicateCodes = rejectedDuplicates(registry);
        Map<String, String> moduleVersions = moduleVersions(modules);

        List<DependencyDiagnostic> diagnostics = new ArrayList<>();
        List<OptionalDependency> degradedOptional = new ArrayList<>();
        Map<String, Set<String>> edges = new TreeMap<>();
        Map<String, Set<String>> requiredEdges = new TreeMap<>();
        Map<String, Set<String>> codesByCapability = new HashMap<>();
        for (String id : registered.keySet()) {
            edges.put(id, new TreeSet<>());
            requiredEdges.put(id, new TreeSet<>());
        }

        for (CapabilityEntry entry : registered.values()) {
            String id = entry.catalogueId();
            DependencyFacts facts = entry.dependency();
            for (DependencyRef ref : facts.requiredCapabilities()) {
                CapabilityEntry target = registered.get(ref.id());
                if (target != null) {
                    if (target.contractVersion().equals(ref.version())) {
                        edges.get(id).add(ref.id());
                        requiredEdges.get(id).add(ref.id());
                    } else {
                        add(diagnostics, codesByCapability, id, CONTRACT_INCOMPATIBLE, reference(ref));
                    }
                } else if (duplicateCodes.containsKey(ref.id())) {
                    for (String code : duplicateCodes.get(ref.id())) {
                        add(diagnostics, codesByCapability, id, code, ref.id());
                    }
                } else {
                    add(diagnostics, codesByCapability, id, DEPENDENCY_UNSATISFIED, reference(ref));
                }
            }
            for (DependencyRef ref : facts.optionalCapabilities()) {
                CapabilityEntry target = registered.get(ref.id());
                if (target == null) {
                    if (duplicateCodes.containsKey(ref.id())) {
                        for (String code : duplicateCodes.get(ref.id())) {
                            add(diagnostics, codesByCapability, id, code, ref.id());
                        }
                    } else {
                        degradedOptional.add(new OptionalDependency(id, ref.id(), ref.version()));
                    }
                } else if (target.contractVersion().equals(ref.version())) {
                    edges.get(id).add(ref.id());
                } else {
                    add(diagnostics, codesByCapability, id, CONTRACT_INCOMPATIBLE, reference(ref));
                }
            }
            for (DependencyRef ref : facts.incompatibilities()) {
                CapabilityEntry target = registered.get(ref.id());
                if (target != null && target.contractVersion().equals(ref.version())) {
                    add(diagnostics, codesByCapability, id, CONTRACT_INCOMPATIBLE, reference(ref));
                }
            }
            for (DependencyRef ref : facts.requiredModules()) {
                String version = moduleVersions.get(ref.id());
                if (version == null) {
                    add(diagnostics, codesByCapability, id, DEPENDENCY_UNSATISFIED, reference(ref));
                } else if (!version.equals(ref.version())) {
                    add(diagnostics, codesByCapability, id, CONTRACT_INCOMPATIBLE, reference(ref));
                }
            }
            for (DependencyRef ref : facts.platformVersions()) {
                add(diagnostics, codesByCapability, id, DEPENDENCY_UNSATISFIED, reference(ref));
            }
        }

        Set<String> cyclic = cyclicNodes(edges);
        for (String id : cyclic) {
            add(diagnostics, codesByCapability, id, DEPENDENCY_CYCLE, id);
        }
        Set<String> blocked = new HashSet<>(codesByCapability.keySet());
        Set<String> cycleBlocked = new HashSet<>(cyclic);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String id : registered.keySet()) {
                if (blocked.contains(id)) continue;
                for (String required : requiredEdges.get(id)) {
                    if (!blocked.contains(required)) continue;
                    if (cycleBlocked.contains(required)) {
                        add(diagnostics, codesByCapability, id, DEPENDENCY_CYCLE, required);
                        cycleBlocked.add(id);
                    } else {
                        add(diagnostics, codesByCapability, id, DEPENDENCY_UNSATISFIED, required);
                    }
                    blocked.add(id);
                    changed = true;
                    break;
                }
            }
        }

        List<String> order = topologicalOrder(registered.keySet(), edges, blocked);
        List<DependencyDiagnostic> sortedDiagnostics = diagnostics.stream()
                .distinct()
                .sorted(Comparator.comparing(DependencyDiagnostic::capabilityId)
                        .thenComparing(DependencyDiagnostic::code)
                        .thenComparing(DependencyDiagnostic::reference))
                .toList();
        List<OptionalDependency> sortedDegraded = degradedOptional.stream()
                .distinct()
                .sorted(Comparator.comparing(OptionalDependency::capabilityId)
                        .thenComparing(OptionalDependency::dependencyId)
                        .thenComparing(OptionalDependency::version))
                .toList();
        return new DependencyResolution(order, sortedDegraded, sortedDiagnostics, null);
    }

    private static void add(
            List<DependencyDiagnostic> diagnostics,
            Map<String, Set<String>> codesByCapability,
            String capabilityId,
            String code,
            String reference) {
        diagnostics.add(new DependencyDiagnostic(capabilityId, code, reference));
        codesByCapability
                .computeIfAbsent(capabilityId, ignored -> new TreeSet<>())
                .add(code);
    }

    private static String reference(DependencyRef ref) {
        return ref.id() + "@" + ref.version();
    }

    private static Map<String, Set<String>> rejectedDuplicates(CapabilityRegistry registry) {
        Map<String, Set<String>> duplicates = new TreeMap<>();
        for (RegistrationResult result : registry.results()) {
            if (result.family() != DescriptorFamily.CATALOGUE_RECORD
                    || result.outcome() != Outcome.REJECTED
                    || result.declaredId() == null
                    || !result.codes().contains(CAPABILITY_AMBIGUOUS)) {
                continue;
            }
            duplicates
                    .computeIfAbsent(result.declaredId(), ignored -> new TreeSet<>())
                    .addAll(result.codes());
        }
        return duplicates;
    }

    private static Map<String, String> moduleVersions(ModuleCatalogue modules) {
        Map<String, String> versions = new TreeMap<>();
        for (ModuleCatalogue.Entry entry : modules.modules()) {
            versions.putIfAbsent(entry.manifest().id(), entry.manifest().version());
        }
        return versions;
    }

    private static List<String> topologicalOrder(
            Set<String> registered, Map<String, Set<String>> edges, Set<String> blocked) {
        Map<String, Set<String>> dependents = new TreeMap<>();
        Map<String, Integer> pending = new TreeMap<>();
        for (String id : registered) {
            if (!blocked.contains(id)) dependents.put(id, new TreeSet<>());
        }
        for (String id : dependents.keySet()) {
            int dependencies = 0;
            for (String target : edges.getOrDefault(id, Set.of())) {
                if (!dependents.containsKey(target)) continue;
                dependencies++;
                dependents.get(target).add(id);
            }
            pending.put(id, dependencies);
        }
        PriorityQueue<String> ready = new PriorityQueue<>();
        for (Map.Entry<String, Integer> entry : pending.entrySet()) {
            if (entry.getValue() == 0) ready.add(entry.getKey());
        }
        List<String> order = new ArrayList<>();
        while (!ready.isEmpty()) {
            String id = ready.poll();
            order.add(id);
            for (String dependent : dependents.get(id)) {
                int remaining = pending.get(dependent) - 1;
                pending.put(dependent, remaining);
                if (remaining == 0) ready.add(dependent);
            }
        }
        return List.copyOf(order);
    }

    private static Set<String> cyclicNodes(Map<String, Set<String>> edges) {
        return new Tarjan(edges).run();
    }

    private static final class Tarjan {
        private final Map<String, Set<String>> edges;
        private final Map<String, Integer> index = new HashMap<>();
        private final Map<String, Integer> low = new HashMap<>();
        private final List<String> stack = new ArrayList<>();
        private final Set<String> onStack = new HashSet<>();
        private final Set<String> cyclic = new TreeSet<>();
        private int counter;

        private Tarjan(Map<String, Set<String>> edges) {
            this.edges = edges;
        }

        private Set<String> run() {
            for (String node : new TreeSet<>(edges.keySet())) {
                if (!index.containsKey(node)) visit(node);
            }
            return cyclic;
        }

        private void visit(String node) {
            index.put(node, counter);
            low.put(node, counter);
            counter++;
            stack.add(node);
            onStack.add(node);
            for (String target : edges.getOrDefault(node, Set.of())) {
                if (!edges.containsKey(target)) continue;
                if (!index.containsKey(target)) {
                    visit(target);
                    low.put(node, Math.min(low.get(node), low.get(target)));
                } else if (onStack.contains(target)) {
                    low.put(node, Math.min(low.get(node), index.get(target)));
                }
            }
            if (low.get(node).equals(index.get(node))) {
                List<String> component = new ArrayList<>();
                String popped;
                do {
                    popped = stack.remove(stack.size() - 1);
                    onStack.remove(popped);
                    component.add(popped);
                } while (!popped.equals(node));
                if (component.size() > 1) cyclic.addAll(component);
            }
        }
    }

    /** One deterministic diagnostic: capability, bounded code and reference that failed. */
    public record DependencyDiagnostic(String capabilityId, String code, String reference) {}

    /** Declared optional provider that is not registered; degraded, never a failure. */
    public record OptionalDependency(String capabilityId, String dependencyId, String version) {}

    /**
     * Read-only resolution facts over registered capabilities. {@code order} lists unblocked
     * capabilities with providers before dependents; diagnostics and degraded optional facts are
     * sorted; an unavailable resolution carries no partial facts.
     */
    public record DependencyResolution(
            List<String> order,
            List<OptionalDependency> degradedOptional,
            List<DependencyDiagnostic> diagnostics,
            String unavailableReason) {

        public DependencyResolution {
            order = List.copyOf(order);
            degradedOptional = List.copyOf(degradedOptional);
            diagnostics = List.copyOf(diagnostics);
        }

        public boolean available() {
            return unavailableReason == null;
        }

        public static DependencyResolution unavailable(String reason) {
            return new DependencyResolution(List.of(), List.of(), List.of(), reason);
        }
    }
}
