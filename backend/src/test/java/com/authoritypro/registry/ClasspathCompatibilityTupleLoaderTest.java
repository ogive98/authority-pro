package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CompatibilityEvaluator;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.CompatibilityQuery;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.CompatibilityResult;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRegistry;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRegistry.RecordResult;
import com.authoritypro.platform.runtime.infrastructure.registry.ClasspathCompatibilityTupleLoader;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClasspathCompatibilityTupleLoaderTest {
    private static final CompatibilityEvaluator EVALUATOR = new CompatibilityEvaluator();

    private static CompatibilityQuery query(String capabilityId) {
        return new CompatibilityQuery(capabilityId, "1.0.0", "1.0.0", "1.0.0", "0.1.0", "0.1.0", null);
    }

    @Test
    void packagedScanFindsNoTupleResourceYetAndStaysAvailable() {
        CompatibilityTupleRegistry registry = new ClasspathCompatibilityTupleLoader().load();
        assertTrue(registry.available(), () -> "unavailable: " + registry.unavailableReason());
        assertTrue(registry.tuples().isEmpty());
        assertTrue(registry.results().isEmpty());
        assertEquals(new ClasspathCompatibilityTupleLoader().load(), registry);
        CompatibilityResult untested =
                EVALUATOR.evaluate(registry.tuples(), query("authority.f02.sales.orders.confirm"));
        assertEquals(List.of("COMPATIBILITY_UNTESTED"), untested.codes());
        assertNull(untested.state());
        assertFalse(untested.compatible());
    }

    @Test
    void scansFixtureTuplesAndReportsAcceptedAndRejectedRecords() {
        CompatibilityTupleRegistry registry =
                new ClasspathCompatibilityTupleLoader("classpath*:authority-pro/compat-tuple-fixtures/*.json").load();
        assertTrue(registry.available(), () -> "unavailable: " + registry.unavailableReason());
        assertEquals(1, registry.tuples().size());
        assertEquals(
                "authority.f02.sales.orders.confirm",
                registry.tuples().getFirst().capabilityId());
        assertEquals(2, registry.results().size());
        assertEquals("bad-outcome.json", registry.results().get(0).source());
        assertFalse(registry.results().get(0).accepted());
        assertEquals(List.of("INVALID_ENUM"), registry.results().get(0).codes());
        RecordResult accepted = registry.results().get(1);
        assertTrue(accepted.accepted());
        assertEquals("orders-confirm.json", accepted.source());
        assertEquals(registry.tuples().getFirst().ref(), accepted.tupleRef());
        assertEquals(
                "compatible",
                EVALUATOR
                        .evaluate(registry.tuples(), query("authority.f02.sales.orders.confirm"))
                        .state());
        assertEquals(
                List.of("COMPATIBILITY_UNTESTED"),
                EVALUATOR
                        .evaluate(registry.tuples(), query("authority.f02.sales.orders.cancel"))
                        .codes());
    }

    @Test
    void keepsEveryResourceWhenTwoFilesShareTheSameNameAndFailsClosedOnConflict() {
        CompatibilityTupleRegistry registry = new ClasspathCompatibilityTupleLoader(
                        "classpath*:authority-pro/compat-tuple-collision-*/*.json")
                .load();
        assertTrue(registry.available(), () -> "unavailable: " + registry.unavailableReason());
        assertTrue(registry.tuples().isEmpty());
        assertEquals(2, registry.results().size());
        for (RecordResult result : registry.results()) {
            assertFalse(result.accepted());
            assertNull(result.tupleRef());
            assertEquals(List.of("CONTRACT_INCOMPATIBLE"), result.codes());
        }
        assertEquals(
                List.of("COMPATIBILITY_UNTESTED"),
                EVALUATOR
                        .evaluate(registry.tuples(), query("authority.f02.sales.orders.read"))
                        .codes());
    }
}
