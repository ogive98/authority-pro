package com.authoritypro.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.ContractBoundary;
import com.authoritypro.platform.runtime.application.ContractCatalogue;
import com.authoritypro.platform.runtime.application.ContractPayload;
import com.authoritypro.platform.runtime.application.ContractRegistration;
import com.authoritypro.platform.runtime.application.ContractResult;
import com.authoritypro.platform.runtime.application.TypedCommand;
import com.authoritypro.platform.runtime.application.TypedQuery;
import com.authoritypro.platform.runtime.domain.ContractContext;
import com.authoritypro.platform.runtime.domain.ContractDescriptor;
import com.authoritypro.platform.runtime.domain.ContractEngineException;
import com.authoritypro.platform.runtime.domain.ContractEngineException.Code;
import com.authoritypro.platform.runtime.domain.ContractKind;
import com.authoritypro.platform.runtime.domain.ContractScope;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class ContractEngineTest {
    private static final UUID TENANT = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID OTHER_TENANT = UUID.fromString("20000000-0000-4000-8000-000000000002");
    private static final UUID COMPANY = UUID.fromString("20000000-0000-4000-8000-000000000003");
    private static final UUID SITE = UUID.fromString("20000000-0000-4000-8000-000000000004");
    private static final UUID ACTOR = UUID.fromString("20000000-0000-4000-8000-000000000005");
    private static final UUID OTHER_ACTOR = UUID.fromString("20000000-0000-4000-8000-000000000006");
    private static final UUID REQUEST = UUID.fromString("20000000-0000-4000-8000-000000000007");
    private static final UUID CORRELATION = UUID.fromString("20000000-0000-4000-8000-000000000008");
    private static final String PERMISSION = "tenancy.settings.manage";
    private static final ContractDescriptor COMMAND_DESCRIPTOR =
            new ContractDescriptor(ContractKind.COMMAND, "tenancy.task.update", 1, "tenancy");
    private static final ContractDescriptor QUERY_DESCRIPTOR =
            new ContractDescriptor(ContractKind.QUERY, "tenancy.task.get", 1, "tenancy");

    @Test
    void descriptorsAndScopesValidateStableDeclarations() {
        assertEquals("tenancy.task.update@1", COMMAND_DESCRIPTOR.key());
        assertContractError(
                Code.INVALID_CONTRACT, () -> new ContractDescriptor(null, "tenancy.task.update", 1, "tenancy"));
        assertContractError(
                Code.INVALID_CONTRACT,
                () -> new ContractDescriptor(ContractKind.COMMAND, "Bad Contract", 1, "tenancy"));
        assertContractError(
                Code.INVALID_CONTRACT,
                () -> new ContractDescriptor(ContractKind.COMMAND, "tenancy.task.update", 0, "tenancy"));
        assertContractError(
                Code.INVALID_CONTRACT,
                () -> new ContractDescriptor(ContractKind.COMMAND, "tenancy.task.update", 1, "Bad Provider"));

        assertEquals(
                ContractScope.Kind.CONTROL_PLANE, ContractScope.controlPlane().kind());
        assertEquals(TENANT, ContractScope.tenant(TENANT).tenantId());
        assertEquals(COMPANY, ContractScope.company(TENANT, COMPANY).companyId());
        assertEquals(SITE, ContractScope.site(TENANT, COMPANY, SITE).siteId());
        assertContractError(Code.INVALID_CONTRACT, () -> new ContractScope(null, null, null, null));
        assertContractError(
                Code.INVALID_CONTRACT, () -> new ContractScope(ContractScope.Kind.CONTROL_PLANE, TENANT, null, null));
        assertContractError(
                Code.INVALID_CONTRACT, () -> new ContractScope(ContractScope.Kind.TENANT, null, null, null));
        assertContractError(
                Code.INVALID_CONTRACT, () -> new ContractScope(ContractScope.Kind.TENANT, TENANT, null, SITE));
    }

    @Test
    void contextFailsClosedAndRequiresServerVerifiedScopeActorAndMembership() {
        Set<String> permissions = new HashSet<>(Set.of(PERMISSION));
        ContractContext context =
                new ContractContext(ContractScope.tenant(TENANT), ACTOR, true, permissions, REQUEST, CORRELATION, 3L);
        permissions.add("extra.permission");
        assertEquals(Set.of(PERMISSION), context.permissions());
        assertThrows(
                UnsupportedOperationException.class, () -> context.permissions().add("another.permission"));
        context.requirePermission(PERMISSION);
        context.requireCurrentRevision(3);
        assertContractError(Code.PERMISSION_DENIED, () -> context.requirePermission("audit.read.tenant"));
        assertContractError(Code.INVALID_CONTRACT, () -> context.requirePermission(null));
        assertContractError(Code.REVISION_CONFLICT, () -> context.requireCurrentRevision(4));
        assertContractError(Code.INVALID_CONTRACT, () -> context.requireCurrentRevision(-1));

        assertContractError(
                Code.SCOPE_MISSING,
                () -> new ContractContext(null, ACTOR, true, Set.of(PERMISSION), REQUEST, CORRELATION, null));
        assertContractError(
                Code.ACTOR_MISSING,
                () -> new ContractContext(
                        ContractScope.tenant(TENANT), null, true, Set.of(PERMISSION), REQUEST, CORRELATION, null));
        assertContractError(
                Code.MEMBERSHIP_MISSING,
                () -> new ContractContext(
                        ContractScope.tenant(TENANT), ACTOR, false, Set.of(PERMISSION), REQUEST, CORRELATION, null));
        assertContractError(
                Code.REQUEST_ID_MISSING,
                () -> new ContractContext(
                        ContractScope.tenant(TENANT), ACTOR, true, Set.of(PERMISSION), null, CORRELATION, null));
        assertContractError(
                Code.INVALID_CONTRACT,
                () -> new ContractContext(ContractScope.tenant(TENANT), ACTOR, true, null, REQUEST, CORRELATION, null));
        assertContractError(
                Code.INVALID_CONTRACT,
                () -> new ContractContext(
                        ContractScope.tenant(TENANT),
                        ACTOR,
                        true,
                        Set.of("Bad Permission"),
                        REQUEST,
                        CORRELATION,
                        null));
        assertContractError(
                Code.INVALID_CONTRACT,
                () -> new ContractContext(
                        ContractScope.tenant(TENANT), ACTOR, true, Set.of(PERMISSION), REQUEST, CORRELATION, -1L));
    }

    @Test
    void catalogueResolvesEveryDeclarationAndRejectsInvalidRegistration() {
        InertState state = new InertState();
        InertUpdateCommand command = new InertUpdateCommand(COMMAND_DESCRIPTOR, state, false);
        InertReadQuery query = new InertReadQuery(QUERY_DESCRIPTOR, state);
        ContractRegistration commandRegistration = new ContractRegistration.Command<>(COMMAND_DESCRIPTOR, command);
        ContractRegistration queryRegistration = new ContractRegistration.Query<>(QUERY_DESCRIPTOR, query);
        ContractCatalogue catalogue =
                ContractCatalogue.of(Set.of("tenancy", "runtime"), List.of(commandRegistration, queryRegistration));

        assertEquals(2, catalogue.size());
        assertEquals(Set.of("tenancy", "runtime"), catalogue.declaredProviders());
        assertEquals(commandRegistration, catalogue.require(COMMAND_DESCRIPTOR));
        assertEquals(queryRegistration, catalogue.require(QUERY_DESCRIPTOR));
        assertInstanceOf(ContractRegistration.Command.class, catalogue.require(COMMAND_DESCRIPTOR));
        assertInstanceOf(ContractRegistration.Query.class, catalogue.require(QUERY_DESCRIPTOR));

        assertContractError(
                Code.UNSUPPORTED_VERSION,
                () -> catalogue.require(
                        new ContractDescriptor(ContractKind.COMMAND, "tenancy.task.update", 2, "tenancy")));
        assertContractError(
                Code.UNKNOWN_CONTRACT,
                () -> catalogue.require(
                        new ContractDescriptor(ContractKind.COMMAND, "tenancy.task.delete", 1, "tenancy")));
        assertContractError(
                Code.KIND_MISMATCH,
                () -> catalogue.require(
                        new ContractDescriptor(ContractKind.QUERY, "tenancy.task.update", 1, "tenancy")));
        assertContractError(
                Code.UNDECLARED_PROVIDER,
                () -> catalogue.require(
                        new ContractDescriptor(ContractKind.COMMAND, "tenancy.task.update", 1, "identity")));
        assertContractError(Code.INVALID_CONTRACT, () -> catalogue.require(null));

        ContractDescriptor duplicateDescriptor =
                new ContractDescriptor(ContractKind.QUERY, "tenancy.task.update", 1, "tenancy");
        ContractRegistration duplicateQuery =
                new ContractRegistration.Query<>(duplicateDescriptor, new InertReadQuery(duplicateDescriptor, state));
        assertContractError(
                Code.DUPLICATE_CONTRACT,
                () -> ContractCatalogue.of(Set.of("tenancy"), List.of(commandRegistration, duplicateQuery)));
        assertContractError(
                Code.UNDECLARED_PROVIDER, () -> ContractCatalogue.of(Set.of("runtime"), List.of(commandRegistration)));
        assertContractError(Code.INVALID_CONTRACT, () -> ContractCatalogue.of(null, List.of()));
        assertContractError(Code.INVALID_CONTRACT, () -> ContractCatalogue.of(Set.of("tenancy"), null));
        assertContractError(Code.INVALID_CONTRACT, () -> ContractCatalogue.of(Set.of("Bad Provider"), List.of()));
        assertContractError(
                Code.INVALID_CONTRACT,
                () -> ContractCatalogue.of(Set.of("tenancy"), java.util.Arrays.asList((ContractRegistration) null)));

        assertContractError(
                Code.MISSING_IMPLEMENTATION,
                () -> new ContractRegistration.Command<UpdatePayload, UpdatedResult>(COMMAND_DESCRIPTOR, null));
        assertContractError(
                Code.KIND_MISMATCH,
                () -> new ContractRegistration.Command<ReadPayload, ReadResult>(QUERY_DESCRIPTOR, null));
        assertContractError(
                Code.KIND_MISMATCH,
                () -> new ContractRegistration.Command<UpdatePayload, UpdatedResult>(QUERY_DESCRIPTOR, command));
        assertContractError(
                Code.KIND_MISMATCH,
                () -> new ContractRegistration.Query<ReadPayload, ReadResult>(COMMAND_DESCRIPTOR, query));
        assertContractError(
                Code.INVALID_CONTRACT,
                () -> new ContractRegistration.Command<UpdatePayload, UpdatedResult>(null, command));
        assertContractError(
                Code.DESCRIPTOR_MISMATCH,
                () -> new ContractRegistration.Command<>(
                        COMMAND_DESCRIPTOR,
                        new InertUpdateCommand(
                                new ContractDescriptor(ContractKind.COMMAND, "tenancy.task.update", 2, "tenancy"),
                                state,
                                false)));
    }

    @Test
    void boundaryGuardsBeforeHandlerAndIgnoresBodyActorScope() {
        InertState state = new InertState();
        InertUpdateCommand command = new InertUpdateCommand(COMMAND_DESCRIPTOR, state, false);
        ContractContext context = new ContractContext(
                ContractScope.tenant(TENANT), ACTOR, true, Set.of(PERMISSION), REQUEST, CORRELATION, 1L);
        UpdatePayload forgedBody = new UpdatePayload(OTHER_TENANT, OTHER_ACTOR, "updated");

        UpdatedResult result = ContractBoundary.command(context, PERMISSION, command, forgedBody);

        assertEquals(new UpdatedResult("result:updated", 2L), result);
        assertEquals(List.of("updated"), state.writes());
        assertEquals(TENANT, state.lastTenantId());
        assertEquals(ACTOR, state.lastActorId());

        InertState deniedState = new InertState();
        InertUpdateCommand deniedCommand = new InertUpdateCommand(COMMAND_DESCRIPTOR, deniedState, false);
        ContractContext denied = new ContractContext(
                ContractScope.tenant(TENANT), ACTOR, true, Set.of("other.permission"), REQUEST, CORRELATION, 1L);
        assertContractError(
                Code.PERMISSION_DENIED, () -> ContractBoundary.command(denied, PERMISSION, deniedCommand, forgedBody));
        assertTrue(deniedState.writes().isEmpty());

        assertContractError(
                Code.SCOPE_MISSING, () -> ContractBoundary.command(null, PERMISSION, deniedCommand, forgedBody));
        assertContractError(
                Code.INVALID_CONTRACT, () -> ContractBoundary.command(context, PERMISSION, null, forgedBody));
        assertContractError(
                Code.INVALID_CONTRACT, () -> ContractBoundary.command(context, PERMISSION, deniedCommand, null));

        TypedCommand<UpdatePayload, UpdatedResult> wrongKindCommand = new TypedCommand<>() {
            @Override
            public ContractDescriptor descriptor() {
                return QUERY_DESCRIPTOR;
            }

            @Override
            public UpdatedResult execute(ContractContext ignored, UpdatePayload payload) {
                throw new AssertionError("Handler must not run");
            }
        };
        assertContractError(
                Code.KIND_MISMATCH, () -> ContractBoundary.command(context, PERMISSION, wrongKindCommand, forgedBody));

        TypedQuery<UpdatePayload, UpdatedResult> wrongKindQuery = new TypedQuery<>() {
            @Override
            public ContractDescriptor descriptor() {
                return COMMAND_DESCRIPTOR;
            }

            @Override
            public UpdatedResult read(ContractContext ignored, UpdatePayload payload) {
                throw new AssertionError("Handler must not run");
            }
        };
        assertContractError(
                Code.KIND_MISMATCH, () -> ContractBoundary.query(context, PERMISSION, wrongKindQuery, forgedBody));
    }

    @Test
    void staleRevisionFailsBeforeMutationAndFailingHandlerRestoresInertState() {
        InertState staleState = new InertState();
        InertUpdateCommand command = new InertUpdateCommand(COMMAND_DESCRIPTOR, staleState, false);
        ContractContext stale = new ContractContext(
                ContractScope.tenant(TENANT), ACTOR, true, Set.of(PERMISSION), REQUEST, CORRELATION, 0L);
        assertContractError(
                Code.REVISION_CONFLICT,
                () -> ContractBoundary.command(
                        stale, PERMISSION, command, new UpdatePayload(TENANT, ACTOR, "updated")));
        assertTrue(staleState.writes().isEmpty());
        assertEquals("initial", staleState.value());
        assertEquals(1L, staleState.revision());

        InertState failingState = new InertState();
        InertUpdateCommand failingCommand = new InertUpdateCommand(COMMAND_DESCRIPTOR, failingState, true);
        ContractContext current = new ContractContext(
                ContractScope.tenant(TENANT), ACTOR, true, Set.of(PERMISSION), REQUEST, CORRELATION, 1L);
        assertThrows(
                IllegalStateException.class,
                () -> ContractBoundary.command(
                        current, PERMISSION, failingCommand, new UpdatePayload(TENANT, ACTOR, "updated")));
        assertTrue(failingState.writes().isEmpty());
        assertTrue(failingState.events().isEmpty());
        assertEquals("initial", failingState.value());
        assertEquals(1L, failingState.revision());
    }

    @Test
    void queryReadsWithoutWriteOrEvent() {
        InertState state = new InertState();
        InertReadQuery query = new InertReadQuery(QUERY_DESCRIPTOR, state);
        ContractContext context = new ContractContext(
                ContractScope.tenant(TENANT), ACTOR, true, Set.of(PERMISSION), REQUEST, CORRELATION, null);

        ReadResult result = ContractBoundary.query(context, PERMISSION, query, new ReadPayload("status"));

        assertEquals(new ReadResult("status:initial"), result);
        assertTrue(state.writes().isEmpty());
        assertTrue(state.events().isEmpty());
        assertEquals(1L, state.revision());

        ContractContext denied = new ContractContext(
                ContractScope.tenant(TENANT), ACTOR, true, Set.of("other.permission"), REQUEST, CORRELATION, null);
        assertContractError(
                Code.PERMISSION_DENIED,
                () -> ContractBoundary.query(denied, PERMISSION, query, new ReadPayload("status")));
        assertTrue(state.writes().isEmpty());
        assertTrue(state.events().isEmpty());
    }

    private static void assertContractError(Code expected, Executable executable) {
        ContractEngineException failure = assertThrows(ContractEngineException.class, executable);
        assertEquals(expected, failure.code());
        assertEquals(expected.name(), failure.getMessage());
    }

    private record UpdatePayload(UUID tenantId, UUID actorId, String value) implements ContractPayload {}

    private record UpdatedResult(String reference, long revision) implements ContractResult {}

    private record ReadPayload(String key) implements ContractPayload {}

    private record ReadResult(String value) implements ContractResult {}

    private static final class InertUpdateCommand implements TypedCommand<UpdatePayload, UpdatedResult> {
        private final ContractDescriptor descriptor;
        private final InertState state;
        private final boolean failAfterWrite;

        private InertUpdateCommand(ContractDescriptor descriptor, InertState state, boolean failAfterWrite) {
            this.descriptor = descriptor;
            this.state = state;
            this.failAfterWrite = failAfterWrite;
        }

        @Override
        public ContractDescriptor descriptor() {
            return descriptor;
        }

        @Override
        public UpdatedResult execute(ContractContext context, UpdatePayload payload) {
            context.requireCurrentRevision(state.revision());
            return state.atomically(() -> {
                state.recordContext(context);
                state.write(payload.value());
                if (failAfterWrite) {
                    throw new IllegalStateException("Inert failure");
                }
                return new UpdatedResult("result:" + payload.value(), state.revision());
            });
        }
    }

    private static final class InertReadQuery implements TypedQuery<ReadPayload, ReadResult> {
        private final ContractDescriptor descriptor;
        private final InertState state;

        private InertReadQuery(ContractDescriptor descriptor, InertState state) {
            this.descriptor = descriptor;
            this.state = state;
        }

        @Override
        public ContractDescriptor descriptor() {
            return descriptor;
        }

        @Override
        public ReadResult read(ContractContext context, ReadPayload payload) {
            return new ReadResult(state.read(payload.key()));
        }
    }

    private static final class InertState {
        private final List<String> writes = new ArrayList<>();
        private final List<String> events = new ArrayList<>();
        private String value = "initial";
        private long revision = 1L;
        private ContractScope lastScope;
        private UUID lastTenantId;
        private UUID lastActorId;

        private void recordContext(ContractContext context) {
            lastScope = context.scope();
            lastTenantId = context.scope().tenantId();
            lastActorId = context.actorId();
        }

        private void write(String next) {
            writes.add(next);
            value = next;
            revision++;
        }

        private void publish(String event) {
            events.add(event);
        }

        private String read(String key) {
            return key + ":" + value;
        }

        private <T> T atomically(Supplier<T> work) {
            String previousValue = value;
            long previousRevision = revision;
            int previousWrites = writes.size();
            int previousEvents = events.size();
            try {
                return work.get();
            } catch (RuntimeException failure) {
                value = previousValue;
                revision = previousRevision;
                while (writes.size() > previousWrites) {
                    writes.removeLast();
                }
                while (events.size() > previousEvents) {
                    events.removeLast();
                }
                throw failure;
            }
        }

        private List<String> writes() {
            return List.copyOf(writes);
        }

        private List<String> events() {
            return List.copyOf(events);
        }

        private String value() {
            return value;
        }

        private long revision() {
            return revision;
        }

        private ContractScope lastScope() {
            return lastScope;
        }

        private UUID lastTenantId() {
            return lastTenantId;
        }

        private UUID lastActorId() {
            return lastActorId;
        }
    }
}
