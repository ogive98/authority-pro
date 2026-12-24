package com.authoritypro.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CommandIdempotency;
import com.authoritypro.platform.runtime.application.OutboxPublisher;
import com.authoritypro.platform.runtime.application.RuntimeScheduler;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcCommandIdempotency;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcOutboxPublisher;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcRuntimeScheduler;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Exactly one production publication mechanism: no framework registry, no second producer log. */
class OutboxArchitectureTest {
    private static final String BASE = "com.authoritypro.platform";

    @Test
    void publicationInsertsExistInExactlyTheApprovedProductionAdapters() throws IOException, URISyntaxException {
        Path output = Path.of(JdbcOutboxPublisher.class
                .getProtectionDomain()
                .getCodeSource()
                .getLocation()
                .toURI());
        assertTrue(Files.isDirectory(output), "Production classes directory is missing: " + output);
        List<Path> classes = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(output.resolve("com/authoritypro/platform"))) {
            walk.filter(path -> path.toString().endsWith(".class")).forEach(classes::add);
        }
        assertFalse(classes.isEmpty(), "Production bytecode scan found no platform classes");

        assertEquals(
                Set.of(JdbcOutboxPublisher.class.getName()),
                classesContaining(classes, output, "INSERT INTO runtime.outbox_event"),
                "The publication log has exactly one producer");
        assertEquals(
                Set.of(JdbcOutboxPublisher.class.getName()),
                classesContaining(classes, output, "INSERT INTO runtime.outbox_delivery"),
                "Delivery rows are created only by the producer");
        assertEquals(
                Set.of("com.authoritypro.platform.runtime.infrastructure.persistence.JdbcConsumerInbox"),
                classesContaining(classes, output, "INSERT INTO runtime.inbox"),
                "Inbox receipts are written only by the consumer inbox adapter");
        assertEquals(
                Set.of("com.authoritypro.platform.runtime.infrastructure.persistence.JdbcOutboxDispatcher"),
                classesContaining(classes, output, "INSERT INTO runtime.replay_audit"),
                "Replay audit rows are written only by the audited replay path");
        assertEquals(
                Set.of("com.authoritypro.platform.runtime.infrastructure.persistence.JdbcRuntimeScheduler"),
                classesContaining(classes, output, "INSERT INTO runtime.work_schedule"),
                "Work schedule rows are written only by the single Runtime scheduler primitive");
        assertEquals(
                Set.of("com.authoritypro.platform.runtime.infrastructure.persistence.JdbcCommandIdempotency"),
                classesContaining(classes, output, "INSERT INTO runtime.command_idempotency"),
                "Command idempotency claims are written only by the command idempotency adapter");
        assertEquals(
                Set.of("com.authoritypro.platform.runtime.infrastructure.persistence.JdbcCommandIdempotency"),
                classesContaining(classes, output, "UPDATE runtime.command_idempotency"),
                "Command idempotency state is updated only by the command idempotency adapter");
        String workflowRuntime = "com.authoritypro.platform.runtime.infrastructure.persistence.JdbcWorkflowRuntime";
        for (String token : List.of(
                "INSERT INTO runtime.workflow_definition",
                "INSERT INTO runtime.workflow_definition_step",
                "INSERT INTO runtime.workflow_instance",
                "UPDATE runtime.workflow_instance",
                "INSERT INTO runtime.workflow_history",
                "INSERT INTO runtime.workflow_compensation",
                "UPDATE runtime.workflow_compensation",
                "INSERT INTO runtime.workflow_step_receipt")) {
            assertEquals(
                    Set.of(workflowRuntime),
                    classesContaining(classes, output, token),
                    "Workflow durable state is written only by the workflow runtime adapter: " + token);
        }

        assertEquals(
                0,
                classesContaining(classes, output, "org/springframework/modulith/events")
                                .size()
                        + classesContaining(classes, output, "org.springframework.modulith.events")
                                .size(),
                "The Spring Modulith durable event registry must not appear in production bytecode");
        assertEquals(
                0,
                classesContaining(classes, output, "app.platform_scope").size(),
                "No production class may rely on a global tenant-bypass scope");
        assertEquals(
                0,
                classesContaining(classes, output, "org.springframework.modulith.events.jdbc")
                        .size());
    }

    @Test
    void thereIsOnlyOneProductionOutboxPublisherImplementation() {
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE);
        Set<String> implementations = new TreeSet<>();
        for (JavaClass type : classes) {
            if (!type.isInterface()
                    && type.isAssignableTo(OutboxPublisher.class)
                    && !type.getName().equals(OutboxPublisher.class.getName())) {
                implementations.add(type.getName());
            }
            assertFalse(
                    type.getName().startsWith("org.springframework.modulith.events"),
                    "Spring Modulith events leaked into production classes: " + type.getName());
        }
        assertEquals(Set.of(JdbcOutboxPublisher.class.getName()), implementations);
    }

    @Test
    void thereIsOnlyOneSchedulerPrimitiveAndOneCommandIdempotencyImplementation() {
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE);
        Set<String> schedulers = new TreeSet<>();
        Set<String> idempotencies = new TreeSet<>();
        for (JavaClass type : classes) {
            if (!type.isInterface()
                    && type.isAssignableTo(RuntimeScheduler.class)
                    && !type.getName().equals(RuntimeScheduler.class.getName())) {
                schedulers.add(type.getName());
            }
            if (!type.isInterface()
                    && type.isAssignableTo(CommandIdempotency.class)
                    && !type.getName().equals(CommandIdempotency.class.getName())) {
                idempotencies.add(type.getName());
            }
        }
        assertEquals(Set.of(JdbcRuntimeScheduler.class.getName()), schedulers);
        assertEquals(Set.of(JdbcCommandIdempotency.class.getName()), idempotencies);
    }

    private static Set<String> classesContaining(List<Path> classes, Path root, String token) throws IOException {
        Set<String> matches = new TreeSet<>();
        byte[] needle = token.getBytes(StandardCharsets.UTF_8);
        for (Path path : classes) {
            byte[] content = Files.readAllBytes(path);
            if (contains(content, needle)) {
                String relative = root.relativize(path).toString().replace('\\', '/');
                matches.add(relative.substring(0, relative.length() - ".class".length())
                        .replace('/', '.'));
            }
        }
        return matches;
    }

    private static boolean contains(byte[] haystack, byte[] needle) {
        outer:
        for (int index = 0; index <= haystack.length - needle.length; index++) {
            for (int offset = 0; offset < needle.length; offset++) {
                if (haystack[index + offset] != needle[offset]) continue outer;
            }
            return true;
        }
        return false;
    }
}
