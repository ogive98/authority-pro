package com.authoritypro.platform.runtime.infrastructure.persistence;

import com.authoritypro.platform.runtime.application.ClaimedWorkflowWork;
import com.authoritypro.platform.runtime.application.CommandExecutionResult;
import com.authoritypro.platform.runtime.application.PublishWorkflowDefinitionRequest;
import com.authoritypro.platform.runtime.application.SimulateWorkflowRequest;
import com.authoritypro.platform.runtime.application.StartWorkflowRequest;
import com.authoritypro.platform.runtime.application.WorkflowAction;
import com.authoritypro.platform.runtime.application.WorkflowAuthorization;
import com.authoritypro.platform.runtime.application.WorkflowAuthorizationRequest;
import com.authoritypro.platform.runtime.application.WorkflowDispatchOutcome;
import com.authoritypro.platform.runtime.application.WorkflowDispatchResult;
import com.authoritypro.platform.runtime.application.WorkflowHistoryView;
import com.authoritypro.platform.runtime.application.WorkflowInstanceCommandRequest;
import com.authoritypro.platform.runtime.application.WorkflowInstanceView;
import com.authoritypro.platform.runtime.application.WorkflowSimulatedStep;
import com.authoritypro.platform.runtime.application.WorkflowSimulationResult;
import com.authoritypro.platform.runtime.application.WorkflowStepContext;
import com.authoritypro.platform.runtime.application.WorkflowStepHandler;
import com.authoritypro.platform.runtime.application.WorkflowStepRegistry;
import com.authoritypro.platform.runtime.domain.CommandFingerprint;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyRequest;
import com.authoritypro.platform.runtime.domain.CommandResult;
import com.authoritypro.platform.runtime.domain.CommandScope;
import com.authoritypro.platform.runtime.domain.OutboxMessage;
import com.authoritypro.platform.runtime.domain.OutboxPolicy;
import com.authoritypro.platform.runtime.domain.WorkerIdentity;
import com.authoritypro.platform.runtime.domain.WorkflowCompensationStatus;
import com.authoritypro.platform.runtime.domain.WorkflowDefinition;
import com.authoritypro.platform.runtime.domain.WorkflowErrorCode;
import com.authoritypro.platform.runtime.domain.WorkflowEvents;
import com.authoritypro.platform.runtime.domain.WorkflowHistoryEvent;
import com.authoritypro.platform.runtime.domain.WorkflowInstanceState;
import com.authoritypro.platform.runtime.domain.WorkflowPhase;
import com.authoritypro.platform.runtime.domain.WorkflowPolicy;
import com.authoritypro.platform.runtime.domain.WorkflowRejectedException;
import com.authoritypro.platform.runtime.domain.WorkflowRules;
import com.authoritypro.platform.runtime.domain.WorkflowStepDefinition;
import com.authoritypro.platform.runtime.domain.WorkflowStepException;
import com.authoritypro.platform.runtime.domain.WorkflowStepMode;
import com.authoritypro.platform.runtime.infrastructure.observability.RuntimeMetrics;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/**
 * Durable workflow execution on the single ADR-0006 outbox/scheduler primitive. All workflow
 * state, history, compensation and receipts live in tenant-scoped RLS tables; command entry points
 * are idempotent and every execution attempt is lease/token fenced.
 */
public final class JdbcWorkflowRuntime {
    public static final String DEFINITION_PUBLISH_CONTRACT = "workflow.definition.publish";
    public static final String INSTANCE_START_CONTRACT = "workflow.instance.start";
    public static final String INSTANCE_SUSPEND_CONTRACT = "workflow.instance.suspend";
    public static final String INSTANCE_RESUME_CONTRACT = "workflow.instance.resume";
    public static final String INSTANCE_APPROVE_CONTRACT = "workflow.instance.approve";
    public static final String INSTANCE_REJECT_CONTRACT = "workflow.instance.reject";
    public static final String INSTANCE_CANCEL_CONTRACT = "workflow.instance.cancel";
    public static final int COMMAND_VERSION = 1;
    private static final int TENANT_SCAN_LIMIT = 20;
    private static final String SET_CONTEXT =
            "SELECT set_config('app.tenant_id', ?, true), set_config('app.user_id', ?, true)";
    private static final String LOCK_SCHEDULE_ROW =
            "SELECT 1 FROM runtime.work_schedule WHERE tenant_id = ? FOR UPDATE";
    private static final String INSERT_DEFINITION =
            """
            INSERT INTO runtime.workflow_definition (tenant_id, workflow_key, definition_version,
                published_by, published_at, created_at)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (tenant_id, workflow_key, definition_version) DO NOTHING
            """;
    private static final String INSERT_DEFINITION_STEP =
            """
            INSERT INTO runtime.workflow_definition_step (tenant_id, workflow_key, definition_version,
                step_order, step_key, contract, contract_version, mode, max_attempts, timeout_seconds,
                compensation_contract, compensation_version)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String SELECT_DEFINITION_STEPS =
            """
            SELECT step_order, step_key, contract, contract_version, mode, max_attempts, timeout_seconds,
                compensation_contract, compensation_version
            FROM runtime.workflow_definition_step
            WHERE tenant_id = ? AND workflow_key = ? AND definition_version = ?
            ORDER BY step_order
            """;
    private static final String SELECT_DEFINITION_STEP =
            """
            SELECT step_order, step_key, contract, contract_version, mode, max_attempts, timeout_seconds,
                compensation_contract, compensation_version
            FROM runtime.workflow_definition_step
            WHERE tenant_id = ? AND workflow_key = ? AND definition_version = ? AND step_order = ?
            """;
    private static final String INSERT_INSTANCE =
            """
            INSERT INTO runtime.workflow_instance (tenant_id, instance_id, workflow_key, definition_version,
                status, current_step_order, attempt_count, input_payload, correlation_id, initiator_actor_id,
                lease_owner, lease_token, lease_expires_at, lease_claimed_at, next_action_at, failure_code,
                compensation_target, version, history_count, created_at, updated_at, completed_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String INSTANCE_COLUMNS =
            """
            tenant_id, instance_id, workflow_key, definition_version, status, current_step_order,
            attempt_count, input_payload, correlation_id, initiator_actor_id, lease_owner, lease_token,
            lease_expires_at, lease_claimed_at, next_action_at, failure_code, compensation_target,
            version, history_count, created_at, updated_at, completed_at
            """;
    private static final String SELECT_INSTANCE =
            "SELECT " + INSTANCE_COLUMNS + " FROM runtime.workflow_instance WHERE tenant_id = ? AND instance_id = ?";
    private static final String SELECT_INSTANCE_FOR_UPDATE = SELECT_INSTANCE + " FOR NO KEY UPDATE";
    private static final String SELECT_DUE_INSTANCE_FOR_UPDATE = "SELECT " + INSTANCE_COLUMNS
            + """
                     FROM runtime.workflow_instance
                    WHERE tenant_id = ? AND status IN ('RUNNING', 'COMPENSATING') AND next_action_at <= ?
                    ORDER BY next_action_at, instance_id
                    LIMIT 1
                    FOR NO KEY UPDATE SKIP LOCKED
                    """;
    private static final String UPDATE_INSTANCE =
            """
            UPDATE runtime.workflow_instance SET status = ?, current_step_order = ?, attempt_count = ?,
                lease_owner = ?, lease_token = ?, lease_expires_at = ?, lease_claimed_at = ?,
                next_action_at = ?, failure_code = ?, compensation_target = ?, version = ?,
                history_count = ?, updated_at = ?, completed_at = ?
            WHERE tenant_id = ? AND instance_id = ? AND version = ?
            """;
    private static final String INSERT_HISTORY =
            """
            INSERT INTO runtime.workflow_history (tenant_id, instance_id, history_order, event_type,
                step_order, detail_code, actor_id, occurred_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String SELECT_HISTORY =
            """
            SELECT history_order, event_type, step_order, detail_code, actor_id, occurred_at
            FROM runtime.workflow_history
            WHERE tenant_id = ? AND instance_id = ?
            ORDER BY history_order
            """;
    private static final String INSERT_COMPENSATIONS =
            """
            INSERT INTO runtime.workflow_compensation (tenant_id, instance_id, step_order, step_key, contract,
                contract_version, status, attempt_count, max_attempts, timeout_seconds, last_error_code,
                started_at, completed_at)
            SELECT h.tenant_id, h.instance_id, s.step_order, s.step_key, s.compensation_contract,
                s.compensation_version, 'PENDING', 0, s.max_attempts, s.timeout_seconds, NULL, NULL, NULL
            FROM runtime.workflow_history h
            JOIN runtime.workflow_definition_step s
              ON s.tenant_id = h.tenant_id AND s.workflow_key = ? AND s.definition_version = ?
                 AND s.step_order = h.step_order
            WHERE h.tenant_id = ? AND h.instance_id = ? AND h.event_type = 'STEP_COMPLETED'
              AND s.compensation_contract IS NOT NULL
            ON CONFLICT (tenant_id, instance_id, step_order) DO NOTHING
            """;
    private static final String COUNT_COMPENSATIONS =
            "SELECT count(*) FROM runtime.workflow_compensation WHERE tenant_id = ? AND instance_id = ? AND status IN ('PENDING', 'LEASED')";
    private static final String SELECT_RECEIPT =
            "SELECT 1 FROM runtime.workflow_step_receipt WHERE tenant_id = ? AND instance_id = ? AND phase = ? AND step_order = ?";
    private static final String COMPENSATION_COLUMNS =
            """
            tenant_id, instance_id, step_order, step_key, contract, contract_version, status,
            attempt_count, max_attempts, timeout_seconds, last_error_code, started_at, completed_at
            """;
    private static final String SELECT_ACTIVE_COMPENSATION_FOR_UPDATE = "SELECT " + COMPENSATION_COLUMNS
            + """
                     FROM runtime.workflow_compensation
                    WHERE tenant_id = ? AND instance_id = ? AND status IN ('PENDING', 'LEASED')
                    ORDER BY step_order DESC
                    LIMIT 1
                    FOR UPDATE
                    """;
    private static final String SELECT_COMPENSATION_FOR_UPDATE = "SELECT " + COMPENSATION_COLUMNS
            + " FROM runtime.workflow_compensation WHERE tenant_id = ? AND instance_id = ? AND step_order = ? FOR UPDATE";
    private static final String UPDATE_COMPENSATION =
            """
            UPDATE runtime.workflow_compensation SET status = ?, attempt_count = ?, last_error_code = ?,
                started_at = ?, completed_at = ?
            WHERE tenant_id = ? AND instance_id = ? AND step_order = ?
            """;
    private static final String INSERT_RECEIPT =
            """
            INSERT INTO runtime.workflow_step_receipt (tenant_id, instance_id, phase, step_order,
                attempt_count, contract, contract_version, executed_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (tenant_id, instance_id, phase, step_order) DO NOTHING
            """;

    private final DataSource dataSource;
    private final com.authoritypro.platform.runtime.application.CommandIdempotency idempotency;
    private final com.authoritypro.platform.runtime.application.OutboxPublisher publisher;
    private final WorkflowStepRegistry registry;
    private final WorkflowPolicy policy;
    private final RuntimeMetrics metrics;
    private final OutboxPolicy outboxPolicy = OutboxPolicy.PRODUCTION;
    private final JdbcRuntimeScheduler scheduler = new JdbcRuntimeScheduler();

    public JdbcWorkflowRuntime(
            DataSource dataSource,
            com.authoritypro.platform.runtime.application.CommandIdempotency idempotency,
            com.authoritypro.platform.runtime.application.OutboxPublisher publisher,
            WorkflowStepRegistry registry,
            WorkflowPolicy policy,
            RuntimeMetrics metrics) {
        if (dataSource == null || idempotency == null || publisher == null || registry == null || policy == null) {
            throw WorkflowRules.invalid();
        }
        this.dataSource = dataSource;
        this.idempotency = idempotency;
        this.publisher = publisher;
        this.registry = registry;
        this.policy = policy;
        this.metrics = metrics == null ? RuntimeMetrics.noop() : metrics;
    }

    public CommandExecutionResult publishDefinition(
            PublishWorkflowDefinitionRequest request, WorkflowAuthorization authorization) {
        if (request == null || authorization == null) {
            throw WorkflowRules.invalid();
        }
        WorkflowDefinition definition = request.definition();
        if (definition.steps().size() > policy.maxSteps()) {
            throw WorkflowRules.invalid();
        }
        requireCoverageSteps(definition.steps());
        CommandScope scope = CommandScope.ofTenant(request.tenantId());
        String canonical = "definition|" + WorkflowRules.canonicalDefinition(definition);
        CommandIdempotencyRequest command = command(
                scope,
                request.actorId(),
                DEFINITION_PUBLISH_CONTRACT,
                request.idempotencyKey(),
                canonical,
                request.now());
        return idempotency.execute(
                command,
                connection -> authorizeOrThrow(
                        authorization,
                        connection,
                        new WorkflowAuthorizationRequest(
                                request.tenantId(),
                                request.actorId(),
                                request.actorId(),
                                WorkflowAction.PUBLISH_DEFINITION,
                                definition.workflowKey(),
                                definition.definitionVersion(),
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                request.now())),
                connection -> {
                    int inserted = insertDefinition(connection, request, definition);
                    if (inserted != 1) {
                        throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_DEFINITION_EXISTS);
                    }
                    insertSteps(connection, request.tenantId(), definition);
                    return new CommandResult(
                            "workflow-definition:" + definition.workflowKey() + ":" + definition.definitionVersion(),
                            definition.definitionVersion());
                });
    }

    public CommandExecutionResult start(StartWorkflowRequest request, WorkflowAuthorization authorization) {
        if (request == null || authorization == null) {
            throw WorkflowRules.invalid();
        }
        WorkflowRules.requirePayload(request.inputPayload(), policy.maxPayloadBytes());
        CommandScope scope = CommandScope.ofTenant(request.tenantId());
        String canonical = "start|"
                + WorkflowRules.canonicalStart(
                        request.workflowKey(),
                        request.definitionVersion(),
                        request.correlationId(),
                        request.inputPayload());
        CommandIdempotencyRequest command = command(
                scope, request.actorId(), INSTANCE_START_CONTRACT, request.idempotencyKey(), canonical, request.now());
        return idempotency.execute(
                command,
                connection -> authorizeOrThrow(
                        authorization,
                        connection,
                        new WorkflowAuthorizationRequest(
                                request.tenantId(),
                                request.actorId(),
                                request.actorId(),
                                WorkflowAction.START,
                                request.workflowKey(),
                                request.definitionVersion(),
                                null,
                                null,
                                null,
                                null,
                                null,
                                request.correlationId(),
                                request.now())),
                connection -> startEffects(connection, request));
    }

    public CommandExecutionResult suspend(WorkflowInstanceCommandRequest request, WorkflowAuthorization authorization) {
        return instanceCommand(
                request,
                authorization,
                WorkflowAction.SUSPEND,
                INSTANCE_SUSPEND_CONTRACT,
                "suspend|",
                (connection, instance) -> {
                    if (instance.status != WorkflowInstanceState.RUNNING) {
                        throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_STATE_CONFLICT);
                    }
                    clearLease(instance);
                    instance.status = WorkflowInstanceState.SUSPENDED;
                    instance.nextActionAt = null;
                    long sequence = appendHistory(
                            connection,
                            instance,
                            WorkflowHistoryEvent.INSTANCE_SUSPENDED,
                            instance.currentStepOrder,
                            request.detailCode(),
                            request.actorId(),
                            request.now());
                    emitEvent(
                            connection,
                            instance,
                            WorkflowEvents.INSTANCE_SUSPENDED,
                            sequence,
                            WorkflowInstanceState.SUSPENDED,
                            instance.currentStepOrder,
                            request.detailCode(),
                            request.now());
                });
    }

    public CommandExecutionResult resume(WorkflowInstanceCommandRequest request, WorkflowAuthorization authorization) {
        return instanceCommand(
                request,
                authorization,
                WorkflowAction.RESUME,
                INSTANCE_RESUME_CONTRACT,
                "resume|",
                (connection, instance) -> {
                    if (instance.status != WorkflowInstanceState.SUSPENDED) {
                        throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_STATE_CONFLICT);
                    }
                    clearLease(instance);
                    instance.status = WorkflowInstanceState.RUNNING;
                    instance.attemptCount = 0;
                    instance.nextActionAt = request.now();
                    long sequence = appendHistory(
                            connection,
                            instance,
                            WorkflowHistoryEvent.INSTANCE_RESUMED,
                            instance.currentStepOrder,
                            request.detailCode(),
                            request.actorId(),
                            request.now());
                    emitEvent(
                            connection,
                            instance,
                            WorkflowEvents.INSTANCE_RESUMED,
                            sequence,
                            WorkflowInstanceState.RUNNING,
                            instance.currentStepOrder,
                            request.detailCode(),
                            request.now());
                    metrics.workflowResumed();
                });
    }

    public CommandExecutionResult approve(WorkflowInstanceCommandRequest request, WorkflowAuthorization authorization) {
        return instanceCommand(
                request,
                authorization,
                WorkflowAction.APPROVE,
                INSTANCE_APPROVE_CONTRACT,
                "approve|",
                (connection, instance) -> {
                    requireWaitingApproval(connection, instance);
                    Integer stepOrder = instance.currentStepOrder;
                    long sequence = appendHistory(
                            connection,
                            instance,
                            WorkflowHistoryEvent.APPROVAL_GRANTED,
                            stepOrder,
                            request.detailCode(),
                            request.actorId(),
                            request.now());
                    advanceToNextStep(connection, instance, stepOrder + 1, request.actorId(), request.now());
                    emitEvent(
                            connection,
                            instance,
                            WorkflowEvents.APPROVAL_DECIDED,
                            sequence,
                            instance.status,
                            stepOrder,
                            "APPROVED",
                            request.now());
                });
    }

    public CommandExecutionResult reject(WorkflowInstanceCommandRequest request, WorkflowAuthorization authorization) {
        return instanceCommand(
                request,
                authorization,
                WorkflowAction.REJECT,
                INSTANCE_REJECT_CONTRACT,
                "reject|",
                (connection, instance) -> {
                    requireWaitingApproval(connection, instance);
                    Integer stepOrder = instance.currentStepOrder;
                    long sequence = appendHistory(
                            connection,
                            instance,
                            WorkflowHistoryEvent.APPROVAL_REJECTED,
                            stepOrder,
                            request.detailCode(),
                            request.actorId(),
                            request.now());
                    clearLease(instance);
                    boolean failed = beginCompensation(
                            connection,
                            instance,
                            "APPROVAL_REJECTED",
                            WorkflowInstanceState.FAILED,
                            request.actorId(),
                            request.now());
                    emitEvent(
                            connection,
                            instance,
                            WorkflowEvents.APPROVAL_DECIDED,
                            sequence,
                            instance.status,
                            stepOrder,
                            "REJECTED",
                            request.now());
                    if (failed) {
                        metrics.workflowFailed();
                    }
                });
    }

    public CommandExecutionResult cancel(WorkflowInstanceCommandRequest request, WorkflowAuthorization authorization) {
        return instanceCommand(
                request,
                authorization,
                WorkflowAction.CANCEL,
                INSTANCE_CANCEL_CONTRACT,
                "cancel|",
                (connection, instance) -> {
                    if (instance.status != WorkflowInstanceState.RUNNING
                            && instance.status != WorkflowInstanceState.WAITING_APPROVAL
                            && instance.status != WorkflowInstanceState.SUSPENDED) {
                        throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_STATE_CONFLICT);
                    }
                    clearLease(instance);
                    instance.attemptCount = 0;
                    beginCompensation(
                            connection,
                            instance,
                            null,
                            WorkflowInstanceState.CANCELLED,
                            request.actorId(),
                            request.now());
                });
    }

    public WorkflowSimulationResult simulate(SimulateWorkflowRequest request, WorkflowAuthorization authorization) {
        if (request == null || authorization == null) {
            throw WorkflowRules.invalid();
        }
        WorkflowRules.requirePayload(request.inputPayload(), policy.maxPayloadBytes());
        return inTenant(request.tenantId(), request.actorId(), connection -> {
            authorizeOrThrow(
                    authorization,
                    connection,
                    new WorkflowAuthorizationRequest(
                            request.tenantId(),
                            request.actorId(),
                            request.actorId(),
                            WorkflowAction.SIMULATE,
                            request.workflowKey(),
                            request.definitionVersion(),
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            request.now()));
            List<StepRow> steps =
                    loadSteps(connection, request.tenantId(), request.workflowKey(), request.definitionVersion());
            if (steps.isEmpty()) {
                throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_DEFINITION_NOT_FOUND);
            }
            List<WorkflowSimulatedStep> simulated = new ArrayList<>(steps.size());
            int approvalGates = 0;
            int compensations = 0;
            boolean coverage = true;
            for (StepRow step : steps) {
                simulated.add(new WorkflowSimulatedStep(
                        step.stepOrder,
                        step.stepKey,
                        step.contract,
                        step.contractVersion,
                        step.mode,
                        step.maxAttempts,
                        step.timeoutSeconds,
                        step.compensationContract,
                        step.compensationVersion));
                if (step.mode == WorkflowStepMode.APPROVAL) {
                    approvalGates++;
                } else if (!registry.contains(step.contract, step.contractVersion)) {
                    coverage = false;
                }
                if (step.compensationContract != null) {
                    compensations++;
                    if (!registry.contains(step.compensationContract, step.compensationVersion)) {
                        coverage = false;
                    }
                }
            }
            return new WorkflowSimulationResult(
                    request.workflowKey(),
                    request.definitionVersion(),
                    simulated,
                    approvalGates,
                    compensations,
                    coverage);
        });
    }

    public Optional<WorkflowInstanceView> instance(UUID tenantId, UUID actorId, UUID instanceId) {
        WorkflowRules.requireUuid(tenantId);
        WorkflowRules.requireUuid(actorId);
        WorkflowRules.requireUuid(instanceId);
        return inTenant(tenantId, actorId, connection -> loadInstance(connection, tenantId, instanceId, false)
                .map(this::toView));
    }

    public List<WorkflowHistoryView> history(UUID tenantId, UUID actorId, UUID instanceId) {
        WorkflowRules.requireUuid(tenantId);
        WorkflowRules.requireUuid(actorId);
        WorkflowRules.requireUuid(instanceId);
        return inTenant(tenantId, actorId, connection -> {
            List<WorkflowHistoryView> history = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(SELECT_HISTORY)) {
                statement.setObject(1, tenantId);
                statement.setObject(2, instanceId);
                try (ResultSet row = statement.executeQuery()) {
                    while (row.next()) {
                        history.add(new WorkflowHistoryView(
                                tenantId,
                                instanceId,
                                row.getLong(1),
                                eventType(row.getString(2)),
                                nullableInt(row, 3),
                                row.getString(4),
                                row.getObject(5, UUID.class),
                                row.getTimestamp(6).toInstant()));
                    }
                }
            }
            return List.copyOf(history);
        });
    }

    public Optional<ClaimedWorkflowWork> claimNext(String workerId, Instant now, Duration leaseDuration) {
        WorkerIdentity worker = WorkerIdentity.scheduler(workerId);
        WorkflowRules.requireInstant(now);
        if (leaseDuration == null || leaseDuration.isZero() || leaseDuration.isNegative()) {
            throw WorkflowRules.invalid();
        }
        List<UUID> tenants = dueTenants(now);
        if (tenants.size() >= TENANT_SCAN_LIMIT) {
            metrics.dispatcherSaturation();
        }
        for (UUID tenant : tenants) {
            Optional<ClaimedWorkflowWork> claimed = claimForTenant(tenant, worker, now, leaseDuration);
            if (claimed.isPresent()) {
                return claimed;
            }
        }
        return Optional.empty();
    }

    public Optional<WorkflowDispatchResult> executeNext(
            String workerId, Instant now, WorkflowAuthorization authorization, double jitterFraction) {
        if (authorization == null) {
            throw WorkflowRules.invalid();
        }
        WorkerIdentity worker = WorkerIdentity.scheduler(workerId);
        WorkflowRules.requireInstant(now);
        if (Double.isNaN(jitterFraction) || jitterFraction < 0 || jitterFraction >= 1) {
            throw WorkflowRules.invalid();
        }
        Optional<ClaimedWorkflowWork> claimed = claimNext(workerId, now, policy.defaultLease());
        if (claimed.isEmpty()) {
            return Optional.empty();
        }
        ClaimedWorkflowWork work = claimed.get();
        HandlerOutcome outcome = executeAttempt(work, worker, now, authorization);
        if (outcome.stale) {
            return Optional.of(new WorkflowDispatchResult(work, WorkflowDispatchOutcome.STALE, false));
        }
        WorkflowDispatchResult result = inTenant(work.tenantId(), worker.actorId(), connection -> {
            lockTenantSchedule(connection, work.tenantId(), now);
            Optional<InstanceState> locked = loadInstance(connection, work.tenantId(), work.instanceId(), true);
            if (locked.isEmpty()) {
                return new WorkflowDispatchResult(work, WorkflowDispatchOutcome.STALE, false);
            }
            InstanceState instance = locked.get();
            if (!leaseMatches(instance, work)) {
                return new WorkflowDispatchResult(work, WorkflowDispatchOutcome.STALE, false);
            }
            return completeAttempt(connection, instance, work, outcome, worker, now, jitterFraction);
        });
        return Optional.of(result);
    }

    public int dispatchDue(
            String workerId, Instant now, WorkflowAuthorization authorization, double jitterFraction, int maxActions) {
        if (maxActions < 1) {
            throw WorkflowRules.invalid();
        }
        int processed = 0;
        while (processed < maxActions) {
            Optional<WorkflowDispatchResult> result = executeNext(workerId, now, authorization, jitterFraction);
            if (result.isEmpty()) {
                break;
            }
            processed++;
            if (result.get().outcome() == WorkflowDispatchOutcome.STALE) {
                continue;
            }
        }
        return processed;
    }

    private CommandExecutionResult instanceCommand(
            WorkflowInstanceCommandRequest request,
            WorkflowAuthorization authorization,
            WorkflowAction action,
            String contract,
            String canonicalPrefix,
            InstanceMutation mutation) {
        if (request == null || authorization == null) {
            throw WorkflowRules.invalid();
        }
        CommandScope scope = CommandScope.ofTenant(request.tenantId());
        String canonical =
                canonicalPrefix + WorkflowRules.canonicalInstanceCommand(request.instanceId(), request.detailCode());
        CommandIdempotencyRequest command =
                command(scope, request.actorId(), contract, request.idempotencyKey(), canonical, request.now());
        return idempotency.execute(
                command,
                connection -> authorizeOrThrow(
                        authorization,
                        connection,
                        new WorkflowAuthorizationRequest(
                                request.tenantId(),
                                request.actorId(),
                                request.actorId(),
                                action,
                                null,
                                null,
                                request.instanceId(),
                                null,
                                null,
                                null,
                                null,
                                null,
                                request.now())),
                connection -> {
                    lockTenantSchedule(connection, request.tenantId(), request.now());
                    InstanceState instance = loadInstance(connection, request.tenantId(), request.instanceId(), true)
                            .orElseThrow(
                                    () -> new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_INSTANCE_NOT_FOUND));
                    mutation.apply(connection, instance);
                    persistInstance(connection, instance, request.now());
                    refreshSchedule(connection, request.tenantId());
                    return new CommandResult(request.instanceId().toString(), instance.version);
                });
    }

    private CommandResult startEffects(Connection connection, StartWorkflowRequest request) throws SQLException {
        lockTenantSchedule(connection, request.tenantId(), request.now());
        List<StepRow> steps =
                loadSteps(connection, request.tenantId(), request.workflowKey(), request.definitionVersion());
        if (steps.isEmpty()) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_DEFINITION_NOT_FOUND);
        }
        StepRow first = steps.get(0);
        Instant now = request.now();
        InstanceState instance = new InstanceState();
        instance.tenantId = request.tenantId();
        instance.instanceId = UUID.randomUUID();
        instance.workflowKey = request.workflowKey();
        instance.definitionVersion = request.definitionVersion();
        instance.status = WorkflowInstanceState.RUNNING;
        instance.currentStepOrder = 1;
        instance.attemptCount = 0;
        instance.inputPayload = request.inputPayload();
        instance.correlationId = request.correlationId();
        instance.initiatorActorId = request.actorId();
        instance.version = 1;
        instance.historyCount = 0;
        instance.createdAt = now;
        instance.updatedAt = now;
        instance.nextActionAt = now;
        insertInstance(connection, instance);

        long startedSequence = appendHistory(
                connection, instance, WorkflowHistoryEvent.INSTANCE_STARTED, null, "STARTED", request.actorId(), now);
        emitEvent(
                connection,
                instance,
                WorkflowEvents.INSTANCE_STARTED,
                startedSequence,
                WorkflowInstanceState.RUNNING,
                null,
                "STARTED",
                now);
        if (first.mode == WorkflowStepMode.APPROVAL) {
            instance.status = WorkflowInstanceState.WAITING_APPROVAL;
            instance.nextActionAt = null;
            long approvalSequence = appendHistory(
                    connection, instance, WorkflowHistoryEvent.APPROVAL_REQUESTED, 1, null, request.actorId(), now);
            emitEvent(
                    connection,
                    instance,
                    WorkflowEvents.APPROVAL_REQUESTED,
                    approvalSequence,
                    WorkflowInstanceState.WAITING_APPROVAL,
                    1,
                    null,
                    now);
        }
        persistInstance(connection, instance, now);
        refreshSchedule(connection, request.tenantId());
        return new CommandResult(instance.instanceId.toString(), instance.version);
    }

    private Optional<ClaimedWorkflowWork> claimForTenant(
            UUID tenantId, WorkerIdentity worker, Instant now, Duration leaseDuration) {
        return inTenant(tenantId, worker.actorId(), connection -> {
            Optional<Instant> due = scheduler.lockDue(connection, tenantId, now);
            if (due.isEmpty()) {
                return Optional.empty();
            }
            Optional<InstanceState> loaded = selectDueInstanceForUpdate(connection, tenantId, now);
            if (loaded.isEmpty()) {
                refreshSchedule(connection, tenantId);
                return Optional.empty();
            }
            InstanceState instance = loaded.get();
            if (instance.status == WorkflowInstanceState.RUNNING) {
                return claimNormalStep(connection, instance, worker, now, leaseDuration);
            }
            if (instance.status == WorkflowInstanceState.COMPENSATING) {
                return claimCompensation(connection, instance, worker, now, leaseDuration);
            }
            refreshSchedule(connection, tenantId);
            return Optional.empty();
        });
    }

    private Optional<ClaimedWorkflowWork> claimNormalStep(
            Connection connection, InstanceState instance, WorkerIdentity worker, Instant now, Duration leaseDuration)
            throws SQLException {
        StepRow step = loadStep(
                        connection,
                        instance.tenantId,
                        instance.workflowKey,
                        instance.definitionVersion,
                        instance.currentStepOrder)
                .orElseThrow(() -> new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_HISTORY_CORRUPT));
        boolean expiredLease =
                instance.leaseToken != null && instance.leaseExpiresAt != null && !instance.leaseExpiresAt.isAfter(now);
        if (instance.leaseToken != null && !expiredLease) {
            refreshSchedule(connection, instance.tenantId);
            return Optional.empty();
        }
        boolean receiptPresent =
                receiptExists(connection, instance.tenantId, instance.instanceId, WorkflowPhase.STEP, step.stepOrder);
        int nextAttempt;
        if (receiptPresent) {
            nextAttempt = Math.max(1, Math.min(instance.attemptCount, step.maxAttempts));
        } else {
            if (expiredLease && instance.attemptCount >= step.maxAttempts) {
                appendHistory(
                        connection,
                        instance,
                        WorkflowHistoryEvent.STEP_FAILED,
                        step.stepOrder,
                        "LEASE_EXHAUSTED",
                        worker.actorId(),
                        now);
                clearLease(instance);
                instance.attemptCount = 0;
                instance.failureCode = "LEASE_EXHAUSTED";
                boolean failed = beginCompensation(
                        connection, instance, "LEASE_EXHAUSTED", WorkflowInstanceState.FAILED, worker.actorId(), now);
                if (failed) {
                    metrics.workflowFailed();
                }
                persistInstance(connection, instance, now);
                refreshSchedule(connection, instance.tenantId);
                return Optional.empty();
            }
            nextAttempt = instance.attemptCount + 1;
            if (nextAttempt > step.maxAttempts) {
                appendHistory(
                        connection,
                        instance,
                        WorkflowHistoryEvent.STEP_FAILED,
                        step.stepOrder,
                        "ATTEMPTS_EXHAUSTED",
                        worker.actorId(),
                        now);
                clearLease(instance);
                instance.attemptCount = 0;
                instance.failureCode = "ATTEMPTS_EXHAUSTED";
                boolean failed = beginCompensation(
                        connection,
                        instance,
                        "ATTEMPTS_EXHAUSTED",
                        WorkflowInstanceState.FAILED,
                        worker.actorId(),
                        now);
                if (failed) {
                    metrics.workflowFailed();
                }
                persistInstance(connection, instance, now);
                refreshSchedule(connection, instance.tenantId);
                return Optional.empty();
            }
        }
        Duration effectiveLease = minDuration(leaseDuration, policy.leaseFor(step.timeoutSeconds));
        Instant deadline = now.plus(effectiveLease);
        UUID token = UUID.randomUUID();
        instance.attemptCount = nextAttempt;
        instance.leaseOwner = worker.workerId();
        instance.leaseToken = token;
        instance.leaseClaims(now, deadline);
        instance.nextActionAt = deadline;
        appendHistory(
                connection,
                instance,
                WorkflowHistoryEvent.STEP_STARTED,
                step.stepOrder,
                "ATTEMPT-" + nextAttempt,
                worker.actorId(),
                now);
        persistInstance(connection, instance, now);
        refreshSchedule(connection, instance.tenantId);
        return Optional.of(new ClaimedWorkflowWork(
                instance.tenantId,
                instance.instanceId,
                instance.workflowKey,
                instance.definitionVersion,
                WorkflowPhase.STEP,
                step.stepOrder,
                step.stepKey,
                step.contract,
                step.contractVersion,
                nextAttempt,
                step.maxAttempts,
                step.timeoutSeconds,
                token,
                worker.workerId(),
                instance.inputPayload,
                instance.correlationId,
                instance.initiatorActorId,
                deadline));
    }

    private Optional<ClaimedWorkflowWork> claimCompensation(
            Connection connection, InstanceState instance, WorkerIdentity worker, Instant now, Duration leaseDuration)
            throws SQLException {
        Optional<CompensationRow> active = selectActiveCompensationForUpdate(connection, instance);
        if (active.isEmpty()) {
            finalizeCompensationSuccess(connection, instance, worker.actorId(), now);
            persistInstance(connection, instance, now);
            refreshSchedule(connection, instance.tenantId);
            if (instance.status == WorkflowInstanceState.FAILED) {
                metrics.workflowFailed();
            }
            return Optional.empty();
        }
        CompensationRow compensation = active.get();
        boolean expiredLease =
                instance.leaseToken != null && instance.leaseExpiresAt != null && !instance.leaseExpiresAt.isAfter(now);
        if (instance.leaseToken != null && !expiredLease) {
            refreshSchedule(connection, instance.tenantId);
            return Optional.empty();
        }
        boolean receiptPresent = receiptExists(
                connection, instance.tenantId, instance.instanceId, WorkflowPhase.COMPENSATION, compensation.stepOrder);
        int nextAttempt;
        if (receiptPresent) {
            nextAttempt = Math.max(1, Math.min(compensation.attemptCount, compensation.maxAttempts));
        } else {
            if (compensation.status == WorkflowCompensationStatus.LEASED
                    && compensation.attemptCount >= compensation.maxAttempts) {
                failCompensationTerminal(connection, instance, compensation, "LEASE_EXHAUSTED", worker.actorId(), now);
                persistInstance(connection, instance, now);
                refreshSchedule(connection, instance.tenantId);
                metrics.workflowFailed();
                return Optional.empty();
            }
            nextAttempt = compensation.attemptCount + 1;
            if (nextAttempt > compensation.maxAttempts) {
                failCompensationTerminal(
                        connection, instance, compensation, "ATTEMPTS_EXHAUSTED", worker.actorId(), now);
                persistInstance(connection, instance, now);
                refreshSchedule(connection, instance.tenantId);
                metrics.workflowFailed();
                return Optional.empty();
            }
        }
        Duration effectiveLease = minDuration(leaseDuration, policy.leaseFor(compensation.timeoutSeconds));
        Instant deadline = now.plus(effectiveLease);
        UUID token = UUID.randomUUID();
        compensation.status = WorkflowCompensationStatus.LEASED;
        compensation.attemptCount = nextAttempt;
        compensation.startedAt = compensation.startedAt == null ? now : compensation.startedAt;
        compensation.lastErrorCode = null;
        compensation.completedAt = null;
        saveCompensation(connection, compensation);
        instance.leaseOwner = worker.workerId();
        instance.leaseToken = token;
        instance.leaseClaims(now, deadline);
        instance.nextActionAt = deadline;
        appendHistory(
                connection,
                instance,
                WorkflowHistoryEvent.COMPENSATION_STEP_STARTED,
                compensation.stepOrder,
                "ATTEMPT-" + nextAttempt,
                worker.actorId(),
                now);
        persistInstance(connection, instance, now);
        refreshSchedule(connection, instance.tenantId);
        return Optional.of(new ClaimedWorkflowWork(
                instance.tenantId,
                instance.instanceId,
                instance.workflowKey,
                instance.definitionVersion,
                WorkflowPhase.COMPENSATION,
                compensation.stepOrder,
                compensation.stepKey,
                compensation.contract,
                compensation.contractVersion,
                nextAttempt,
                compensation.maxAttempts,
                compensation.timeoutSeconds,
                token,
                worker.workerId(),
                instance.inputPayload,
                instance.correlationId,
                instance.initiatorActorId,
                deadline));
    }

    private HandlerOutcome executeAttempt(
            ClaimedWorkflowWork work, WorkerIdentity worker, Instant now, WorkflowAuthorization authorization) {
        Connection connection = null;
        try {
            connection = dataSource.getConnection();
            if (!connection.getAutoCommit()) {
                throw new SQLException("Ambient transaction refused");
            }
            connection.setAutoCommit(false);
            setContext(connection, work.tenantId(), worker.actorId());
            Optional<InstanceState> loaded = loadInstance(connection, work.tenantId(), work.instanceId(), false);
            if (loaded.isEmpty() || !leaseMatches(loaded.get(), work)) {
                connection.rollback();
                return HandlerOutcome.stale();
            }
            InstanceState instance = loaded.get();
            int inserted = insertReceipt(connection, work, now);
            if (inserted == 0) {
                connection.commit();
                return HandlerOutcome.duplicate();
            }
            WorkflowAction action = work.phase() == WorkflowPhase.STEP
                    ? WorkflowAction.EXECUTE_STEP
                    : WorkflowAction.EXECUTE_COMPENSATION;
            authorizeOrThrow(
                    authorization,
                    connection,
                    new WorkflowAuthorizationRequest(
                            work.tenantId(),
                            worker.actorId(),
                            work.initiatorActorId(),
                            action,
                            work.workflowKey(),
                            work.definitionVersion(),
                            work.instanceId(),
                            work.stepOrder(),
                            work.stepKey(),
                            work.contract(),
                            work.contractVersion(),
                            work.correlationId(),
                            now));
            WorkflowStepHandler handler;
            try {
                handler = registry.requireHandler(work.contract(), work.contractVersion());
            } catch (WorkflowRejectedException failure) {
                throw new WorkflowStepException("WORKFLOW_STEP_UNREGISTERED", true);
            }
            handler.handle(
                    new WorkflowStepContext(
                            work.tenantId(),
                            work.instanceId(),
                            work.workflowKey(),
                            work.definitionVersion(),
                            work.correlationId(),
                            work.initiatorActorId(),
                            work.stepOrder(),
                            work.stepKey(),
                            work.contract(),
                            work.contractVersion(),
                            work.phase(),
                            work.attemptCount(),
                            work.maxAttempts(),
                            work.inputPayload(),
                            work.deadline(),
                            now),
                    connection);
            connection.commit();
            return HandlerOutcome.success();
        } catch (WorkflowStepException failure) {
            rollbackQuietly(connection);
            return HandlerOutcome.failure(failure.errorCode(), failure.deterministic());
        } catch (WorkflowRejectedException failure) {
            rollbackQuietly(connection);
            if (failure.code() == WorkflowErrorCode.WORKFLOW_AUTHORIZATION_DENIED) {
                return HandlerOutcome.failure("WORKFLOW_AUTHORIZATION_DENIED", true);
            }
            throw failure;
        } catch (SQLException failure) {
            rollbackQuietly(connection);
            return HandlerOutcome.failure("HANDLER_TRANSIENT", false);
        } catch (RuntimeException failure) {
            rollbackQuietly(connection);
            return HandlerOutcome.failure("HANDLER_TRANSIENT", false);
        } finally {
            closeQuietly(connection);
        }
    }

    private WorkflowDispatchResult completeAttempt(
            Connection connection,
            InstanceState instance,
            ClaimedWorkflowWork work,
            HandlerOutcome outcome,
            WorkerIdentity worker,
            Instant now,
            double jitterFraction) {
        try {
            UUID actor = worker.actorId();
            if (outcome.errorCode == null) {
                if (work.phase() == WorkflowPhase.STEP) {
                    appendHistory(
                            connection,
                            instance,
                            WorkflowHistoryEvent.STEP_COMPLETED,
                            work.stepOrder(),
                            null,
                            actor,
                            now);
                    advanceToNextStep(connection, instance, work.stepOrder() + 1, actor, now);
                } else {
                    Optional<CompensationRow> active =
                            selectCompensationForUpdate(connection, instance, work.stepOrder());
                    if (active.isEmpty() || active.get().status != WorkflowCompensationStatus.LEASED) {
                        return new WorkflowDispatchResult(work, WorkflowDispatchOutcome.STALE, false);
                    }
                    CompensationRow compensation = active.get();
                    compensation.status = WorkflowCompensationStatus.COMPLETED;
                    compensation.completedAt = now;
                    compensation.lastErrorCode = null;
                    saveCompensation(connection, compensation);
                    appendHistory(
                            connection,
                            instance,
                            WorkflowHistoryEvent.COMPENSATION_STEP_COMPLETED,
                            work.stepOrder(),
                            null,
                            actor,
                            now);
                    clearLease(instance);
                    if (countCompensations(connection, instance) > 0) {
                        instance.status = WorkflowInstanceState.COMPENSATING;
                        instance.attemptCount = 0;
                        instance.nextActionAt = now;
                    } else {
                        finalizeCompensationSuccess(connection, instance, actor, now);
                        if (instance.status == WorkflowInstanceState.FAILED) {
                            metrics.workflowFailed();
                        }
                    }
                }
                persistInstance(connection, instance, now);
                refreshSchedule(connection, instance.tenantId);
                WorkflowDispatchOutcome dispatchOutcome = outcome.duplicate
                        ? WorkflowDispatchOutcome.DUPLICATE_EFFECT
                        : WorkflowDispatchOutcome.COMPLETED;
                return new WorkflowDispatchResult(work, dispatchOutcome, true);
            }

            if (work.phase() == WorkflowPhase.STEP) {
                if (outcome.deterministic || work.attemptCount() >= work.maxAttempts()) {
                    appendHistory(
                            connection,
                            instance,
                            WorkflowHistoryEvent.STEP_FAILED,
                            work.stepOrder(),
                            outcome.errorCode,
                            actor,
                            now);
                    clearLease(instance);
                    instance.attemptCount = 0;
                    instance.failureCode = outcome.errorCode;
                    boolean failed = beginCompensation(
                            connection, instance, outcome.errorCode, WorkflowInstanceState.FAILED, actor, now);
                    persistInstance(connection, instance, now);
                    refreshSchedule(connection, instance.tenantId);
                    if (failed) {
                        metrics.workflowFailed();
                    }
                    return new WorkflowDispatchResult(work, WorkflowDispatchOutcome.FAILED, true);
                }
                long delay = policy.backoffMillis(work.attemptCount(), jitterFraction);
                clearLease(instance);
                instance.nextActionAt = now.plusMillis(delay);
                appendHistory(
                        connection,
                        instance,
                        WorkflowHistoryEvent.STEP_RETRY_SCHEDULED,
                        work.stepOrder(),
                        outcome.errorCode,
                        actor,
                        now);
                persistInstance(connection, instance, now);
                refreshSchedule(connection, instance.tenantId);
                return new WorkflowDispatchResult(work, WorkflowDispatchOutcome.RETRY_SCHEDULED, true);
            }

            Optional<CompensationRow> active = selectCompensationForUpdate(connection, instance, work.stepOrder());
            if (active.isEmpty() || active.get().status != WorkflowCompensationStatus.LEASED) {
                return new WorkflowDispatchResult(work, WorkflowDispatchOutcome.STALE, false);
            }
            CompensationRow compensation = active.get();
            if (outcome.deterministic || work.attemptCount() >= work.maxAttempts()) {
                compensation.status = WorkflowCompensationStatus.FAILED;
                compensation.lastErrorCode = outcome.errorCode;
                compensation.completedAt = now;
                saveCompensation(connection, compensation);
                appendHistory(
                        connection,
                        instance,
                        WorkflowHistoryEvent.COMPENSATION_STEP_FAILED,
                        work.stepOrder(),
                        outcome.errorCode,
                        actor,
                        now);
                clearLease(instance);
                instance.status = WorkflowInstanceState.FAILED;
                instance.failureCode = "COMPENSATION_FAILED";
                instance.compensationTarget = null;
                instance.currentStepOrder = null;
                instance.attemptCount = 0;
                instance.nextActionAt = null;
                instance.completedAt = now;
                long sequence = appendHistory(
                        connection,
                        instance,
                        WorkflowHistoryEvent.INSTANCE_FAILED,
                        null,
                        "COMPENSATION_FAILED",
                        actor,
                        now);
                emitEvent(
                        connection,
                        instance,
                        WorkflowEvents.INSTANCE_FAILED,
                        sequence,
                        WorkflowInstanceState.FAILED,
                        null,
                        "COMPENSATION_FAILED",
                        now);
                persistInstance(connection, instance, now);
                refreshSchedule(connection, instance.tenantId);
                metrics.workflowFailed();
                return new WorkflowDispatchResult(work, WorkflowDispatchOutcome.FAILED, true);
            }
            long delay = policy.backoffMillis(work.attemptCount(), jitterFraction);
            compensation.status = WorkflowCompensationStatus.PENDING;
            compensation.lastErrorCode = outcome.errorCode;
            compensation.completedAt = null;
            saveCompensation(connection, compensation);
            clearLease(instance);
            instance.nextActionAt = now.plusMillis(delay);
            appendHistory(
                    connection,
                    instance,
                    WorkflowHistoryEvent.COMPENSATION_STEP_RETRY_SCHEDULED,
                    work.stepOrder(),
                    outcome.errorCode,
                    actor,
                    now);
            persistInstance(connection, instance, now);
            refreshSchedule(connection, instance.tenantId);
            return new WorkflowDispatchResult(work, WorkflowDispatchOutcome.RETRY_SCHEDULED, true);
        } catch (SQLException failure) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_PERSISTENCE_FAILED, failure);
        }
    }

    private void advanceToNextStep(
            Connection connection, InstanceState instance, int nextOrder, UUID actorId, Instant now)
            throws SQLException {
        clearLease(instance);
        instance.attemptCount = 0;
        Optional<StepRow> next =
                loadStep(connection, instance.tenantId, instance.workflowKey, instance.definitionVersion, nextOrder);
        if (next.isEmpty()) {
            instance.status = WorkflowInstanceState.COMPLETED;
            instance.currentStepOrder = null;
            instance.nextActionAt = null;
            instance.failureCode = null;
            instance.compensationTarget = null;
            instance.completedAt = now;
            long sequence = appendHistory(
                    connection, instance, WorkflowHistoryEvent.INSTANCE_COMPLETED, null, null, actorId, now);
            emitEvent(
                    connection,
                    instance,
                    WorkflowEvents.INSTANCE_COMPLETED,
                    sequence,
                    WorkflowInstanceState.COMPLETED,
                    null,
                    null,
                    now);
            return;
        }
        StepRow step = next.get();
        instance.currentStepOrder = step.stepOrder;
        if (step.mode == WorkflowStepMode.APPROVAL) {
            instance.status = WorkflowInstanceState.WAITING_APPROVAL;
            instance.nextActionAt = null;
            long sequence = appendHistory(
                    connection, instance, WorkflowHistoryEvent.APPROVAL_REQUESTED, step.stepOrder, null, actorId, now);
            emitEvent(
                    connection,
                    instance,
                    WorkflowEvents.APPROVAL_REQUESTED,
                    sequence,
                    WorkflowInstanceState.WAITING_APPROVAL,
                    step.stepOrder,
                    null,
                    now);
        } else {
            instance.status = WorkflowInstanceState.RUNNING;
            instance.nextActionAt = now;
        }
    }

    private boolean beginCompensation(
            Connection connection,
            InstanceState instance,
            String failureCode,
            WorkflowInstanceState target,
            UUID actorId,
            Instant now) {
        try {
            try (PreparedStatement statement = connection.prepareStatement(INSERT_COMPENSATIONS)) {
                statement.setString(1, instance.workflowKey);
                statement.setInt(2, instance.definitionVersion);
                statement.setObject(3, instance.tenantId);
                statement.setObject(4, instance.instanceId);
                statement.executeUpdate();
            }
            int count = countCompensations(connection, instance);
            clearLease(instance);
            instance.attemptCount = 0;
            if (count == 0) {
                instance.status = target;
                instance.failureCode = failureCode;
                instance.compensationTarget = null;
                instance.currentStepOrder = null;
                instance.nextActionAt = null;
                instance.completedAt = now;
                WorkflowHistoryEvent historyEvent = target == WorkflowInstanceState.FAILED
                        ? WorkflowHistoryEvent.INSTANCE_FAILED
                        : WorkflowHistoryEvent.INSTANCE_CANCELLED;
                String event = target == WorkflowInstanceState.FAILED
                        ? WorkflowEvents.INSTANCE_FAILED
                        : WorkflowEvents.INSTANCE_CANCELLED;
                long sequence = appendHistory(connection, instance, historyEvent, null, failureCode, actorId, now);
                emitEvent(connection, instance, event, sequence, target, null, failureCode, now);
                return target == WorkflowInstanceState.FAILED;
            }
            instance.status = WorkflowInstanceState.COMPENSATING;
            instance.compensationTarget = target;
            instance.failureCode = failureCode;
            instance.nextActionAt = now;
            long sequence = appendHistory(
                    connection, instance, WorkflowHistoryEvent.COMPENSATION_STARTED, null, failureCode, actorId, now);
            emitEvent(
                    connection,
                    instance,
                    WorkflowEvents.INSTANCE_COMPENSATING,
                    sequence,
                    WorkflowInstanceState.COMPENSATING,
                    null,
                    failureCode,
                    now);
            return false;
        } catch (SQLException failure) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_PERSISTENCE_FAILED, failure);
        }
    }

    private void finalizeCompensationSuccess(Connection connection, InstanceState instance, UUID actorId, Instant now)
            throws SQLException {
        WorkflowInstanceState target = instance.compensationTarget;
        if (target != WorkflowInstanceState.FAILED && target != WorkflowInstanceState.CANCELLED) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_HISTORY_CORRUPT);
        }
        clearLease(instance);
        instance.status = target;
        instance.compensationTarget = null;
        instance.currentStepOrder = null;
        instance.attemptCount = 0;
        instance.nextActionAt = null;
        instance.completedAt = now;
        if (target == WorkflowInstanceState.FAILED && instance.failureCode == null) {
            instance.failureCode = "WORKFLOW_FAILED";
        }
        WorkflowHistoryEvent historyEvent = target == WorkflowInstanceState.FAILED
                ? WorkflowHistoryEvent.INSTANCE_FAILED
                : WorkflowHistoryEvent.INSTANCE_CANCELLED;
        String event = target == WorkflowInstanceState.FAILED
                ? WorkflowEvents.INSTANCE_FAILED
                : WorkflowEvents.INSTANCE_CANCELLED;
        String detail = target == WorkflowInstanceState.FAILED ? instance.failureCode : null;
        long sequence = appendHistory(connection, instance, historyEvent, null, detail, actorId, now);
        emitEvent(connection, instance, event, sequence, target, null, detail, now);
    }

    private void failCompensationTerminal(
            Connection connection,
            InstanceState instance,
            CompensationRow compensation,
            String errorCode,
            UUID actorId,
            Instant now) {
        try {
            compensation.status = WorkflowCompensationStatus.FAILED;
            compensation.lastErrorCode = errorCode;
            compensation.completedAt = now;
            saveCompensation(connection, compensation);
            appendHistory(
                    connection,
                    instance,
                    WorkflowHistoryEvent.COMPENSATION_STEP_FAILED,
                    compensation.stepOrder,
                    errorCode,
                    actorId,
                    now);
            clearLease(instance);
            instance.status = WorkflowInstanceState.FAILED;
            instance.failureCode = "COMPENSATION_FAILED";
            instance.compensationTarget = null;
            instance.currentStepOrder = null;
            instance.attemptCount = 0;
            instance.nextActionAt = null;
            instance.completedAt = now;
            long sequence = appendHistory(
                    connection,
                    instance,
                    WorkflowHistoryEvent.INSTANCE_FAILED,
                    null,
                    "COMPENSATION_FAILED",
                    actorId,
                    now);
            emitEvent(
                    connection,
                    instance,
                    WorkflowEvents.INSTANCE_FAILED,
                    sequence,
                    WorkflowInstanceState.FAILED,
                    null,
                    "COMPENSATION_FAILED",
                    now);
        } catch (SQLException failure) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_PERSISTENCE_FAILED, failure);
        }
    }

    private void requireWaitingApproval(Connection connection, InstanceState instance) throws SQLException {
        if (instance.status != WorkflowInstanceState.WAITING_APPROVAL) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_STATE_CONFLICT);
        }
        StepRow step = loadStep(
                        connection,
                        instance.tenantId,
                        instance.workflowKey,
                        instance.definitionVersion,
                        instance.currentStepOrder)
                .orElseThrow(() -> new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_HISTORY_CORRUPT));
        if (step.mode != WorkflowStepMode.APPROVAL) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_HISTORY_CORRUPT);
        }
    }

    private void requireCoverageSteps(List<WorkflowStepDefinition> steps) {
        for (WorkflowStepDefinition step : steps) {
            if (step.mode() == WorkflowStepMode.NORMAL && !registry.contains(step.contract(), step.contractVersion())) {
                throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_STEP_UNREGISTERED);
            }
            if (step.hasCompensation() && !registry.contains(step.compensationContract(), step.compensationVersion())) {
                throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_STEP_UNREGISTERED);
            }
        }
    }

    private CommandIdempotencyRequest command(
            CommandScope scope, UUID actorId, String contract, String key, String canonicalInput, Instant now) {
        String fingerprint = CommandFingerprint.compute(scope, contract, COMMAND_VERSION, canonicalInput);
        return new CommandIdempotencyRequest(scope, actorId, contract, COMMAND_VERSION, key, fingerprint, now);
    }

    private static boolean authorizeOrThrow(
            WorkflowAuthorization authorization, Connection connection, WorkflowAuthorizationRequest request)
            throws SQLException {
        if (!authorization.authorize(connection, request)) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_AUTHORIZATION_DENIED);
        }
        return true;
    }

    private List<UUID> dueTenants(Instant now) {
        Connection connection = null;
        try {
            connection = dataSource.getConnection();
            return scheduler.dueTenants(connection, now, TENANT_SCAN_LIMIT);
        } catch (SQLException failure) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_PERSISTENCE_FAILED, failure);
        } finally {
            closeQuietly(connection);
        }
    }

    private void lockTenantSchedule(Connection connection, UUID tenantId, Instant now) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_SCHEDULE_ROW)) {
            statement.setObject(1, tenantId);
            try (ResultSet row = statement.executeQuery()) {
                if (row.next()) {
                    return;
                }
            }
        }
        scheduler.register(connection, tenantId, now);
    }

    private void refreshSchedule(Connection connection, UUID tenantId) throws SQLException {
        scheduler.refresh(connection, tenantId, outboxPolicy);
    }

    private int insertDefinition(
            Connection connection, PublishWorkflowDefinitionRequest request, WorkflowDefinition definition)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_DEFINITION)) {
            statement.setObject(1, request.tenantId());
            statement.setString(2, definition.workflowKey());
            statement.setInt(3, definition.definitionVersion());
            statement.setObject(4, request.actorId());
            statement.setTimestamp(5, Timestamp.from(request.now()));
            statement.setTimestamp(6, Timestamp.from(request.now()));
            return statement.executeUpdate();
        }
    }

    private void insertSteps(Connection connection, UUID tenantId, WorkflowDefinition definition) throws SQLException {
        for (WorkflowStepDefinition step : definition.steps()) {
            try (PreparedStatement statement = connection.prepareStatement(INSERT_DEFINITION_STEP)) {
                statement.setObject(1, tenantId);
                statement.setString(2, definition.workflowKey());
                statement.setInt(3, definition.definitionVersion());
                statement.setInt(4, step.stepOrder());
                statement.setString(5, step.stepKey());
                statement.setString(6, step.contract());
                statement.setInt(7, step.contractVersion());
                statement.setString(8, step.mode().name());
                statement.setInt(9, step.maxAttempts());
                statement.setInt(10, step.timeoutSeconds());
                statement.setString(11, step.compensationContract());
                if (step.compensationVersion() == null) {
                    statement.setNull(12, java.sql.Types.INTEGER);
                } else {
                    statement.setInt(12, step.compensationVersion());
                }
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("Missing workflow definition step insert");
                }
            }
        }
    }

    private List<StepRow> loadSteps(Connection connection, UUID tenantId, String workflowKey, int definitionVersion)
            throws SQLException {
        List<StepRow> steps = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(SELECT_DEFINITION_STEPS)) {
            statement.setObject(1, tenantId);
            statement.setString(2, workflowKey);
            statement.setInt(3, definitionVersion);
            try (ResultSet row = statement.executeQuery()) {
                while (row.next()) {
                    steps.add(stepRow(row));
                }
            }
        }
        return steps;
    }

    private Optional<StepRow> loadStep(
            Connection connection, UUID tenantId, String workflowKey, int definitionVersion, Integer stepOrder)
            throws SQLException {
        if (stepOrder == null) {
            return Optional.empty();
        }
        try (PreparedStatement statement = connection.prepareStatement(SELECT_DEFINITION_STEP)) {
            statement.setObject(1, tenantId);
            statement.setString(2, workflowKey);
            statement.setInt(3, definitionVersion);
            statement.setInt(4, stepOrder);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(stepRow(row)) : Optional.empty();
            }
        }
    }

    private StepRow stepRow(ResultSet row) throws SQLException {
        String mode = row.getString(5);
        WorkflowStepMode stepMode;
        try {
            stepMode = WorkflowStepMode.valueOf(mode);
        } catch (IllegalArgumentException failure) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_HISTORY_CORRUPT, failure);
        }
        int compensationVersion = row.getInt(9);
        Integer nullableCompensationVersion = row.wasNull() ? null : compensationVersion;
        return new StepRow(
                row.getInt(1),
                row.getString(2),
                row.getString(3),
                row.getInt(4),
                stepMode,
                row.getInt(6),
                row.getInt(7),
                row.getString(8),
                nullableCompensationVersion);
    }

    private void insertInstance(Connection connection, InstanceState instance) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_INSTANCE)) {
            statement.setObject(1, instance.tenantId);
            statement.setObject(2, instance.instanceId);
            statement.setString(3, instance.workflowKey);
            statement.setInt(4, instance.definitionVersion);
            statement.setString(5, instance.status.name());
            setNullableInt(statement, 6, instance.currentStepOrder);
            statement.setInt(7, instance.attemptCount);
            statement.setString(8, instance.inputPayload);
            statement.setObject(9, instance.correlationId);
            statement.setObject(10, instance.initiatorActorId);
            statement.setString(11, instance.leaseOwner);
            statement.setObject(12, instance.leaseToken);
            setNullableTimestamp(statement, 13, instance.leaseExpiresAt);
            setNullableTimestamp(statement, 14, instance.leaseClaimedAt);
            setNullableTimestamp(statement, 15, instance.nextActionAt);
            statement.setString(16, instance.failureCode);
            statement.setString(17, instance.compensationTarget == null ? null : instance.compensationTarget.name());
            statement.setLong(18, instance.version);
            statement.setLong(19, instance.historyCount);
            statement.setTimestamp(20, Timestamp.from(instance.createdAt));
            statement.setTimestamp(21, Timestamp.from(instance.updatedAt));
            setNullableTimestamp(statement, 22, instance.completedAt);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Missing workflow instance insert");
            }
        }
    }

    private Optional<InstanceState> loadInstance(
            Connection connection, UUID tenantId, UUID instanceId, boolean forUpdate) throws SQLException {
        String sql = forUpdate ? SELECT_INSTANCE_FOR_UPDATE : SELECT_INSTANCE;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, tenantId);
            statement.setObject(2, instanceId);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(instanceState(row)) : Optional.empty();
            }
        }
    }

    private Optional<InstanceState> selectDueInstanceForUpdate(Connection connection, UUID tenantId, Instant now)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_DUE_INSTANCE_FOR_UPDATE)) {
            statement.setObject(1, tenantId);
            statement.setTimestamp(2, Timestamp.from(now));
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(instanceState(row)) : Optional.empty();
            }
        }
    }

    private InstanceState instanceState(ResultSet row) throws SQLException {
        InstanceState state = new InstanceState();
        state.tenantId = row.getObject(1, UUID.class);
        state.instanceId = row.getObject(2, UUID.class);
        state.workflowKey = row.getString(3);
        state.definitionVersion = row.getInt(4);
        state.status = instanceStatus(row.getString(5));
        state.currentStepOrder = nullableInt(row, 6);
        state.attemptCount = row.getInt(7);
        state.inputPayload = row.getString(8);
        state.correlationId = row.getObject(9, UUID.class);
        state.initiatorActorId = row.getObject(10, UUID.class);
        state.leaseOwner = row.getString(11);
        state.leaseToken = row.getObject(12, UUID.class);
        state.leaseExpiresAt = timestamp(row, 13);
        state.leaseClaimedAt = timestamp(row, 14);
        state.nextActionAt = timestamp(row, 15);
        state.failureCode = row.getString(16);
        String target = row.getString(17);
        state.compensationTarget = target == null ? null : instanceStatus(target);
        state.version = row.getLong(18);
        state.historyCount = row.getLong(19);
        state.createdAt = row.getTimestamp(20).toInstant();
        state.updatedAt = row.getTimestamp(21).toInstant();
        state.completedAt = timestamp(row, 22);
        return state;
    }

    private void persistInstance(Connection connection, InstanceState instance, Instant now) throws SQLException {
        long previousVersion = instance.version;
        long nextVersion = previousVersion + 1;
        instance.updatedAt = now;
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_INSTANCE)) {
            statement.setString(1, instance.status.name());
            setNullableInt(statement, 2, instance.currentStepOrder);
            statement.setInt(3, instance.attemptCount);
            statement.setString(4, instance.leaseOwner);
            statement.setObject(5, instance.leaseToken);
            setNullableTimestamp(statement, 6, instance.leaseExpiresAt);
            setNullableTimestamp(statement, 7, instance.leaseClaimedAt);
            setNullableTimestamp(statement, 8, instance.nextActionAt);
            statement.setString(9, instance.failureCode);
            statement.setString(10, instance.compensationTarget == null ? null : instance.compensationTarget.name());
            statement.setLong(11, nextVersion);
            statement.setLong(12, instance.historyCount);
            statement.setTimestamp(13, Timestamp.from(now));
            setNullableTimestamp(statement, 14, instance.completedAt);
            statement.setObject(15, instance.tenantId);
            statement.setObject(16, instance.instanceId);
            statement.setLong(17, previousVersion);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Workflow instance version conflict");
            }
            instance.version = nextVersion;
        }
    }

    private long appendHistory(
            Connection connection,
            InstanceState instance,
            WorkflowHistoryEvent event,
            Integer stepOrder,
            String detailCode,
            UUID actorId,
            Instant now)
            throws SQLException {
        long order = instance.historyCount + 1;
        try (PreparedStatement statement = connection.prepareStatement(INSERT_HISTORY)) {
            statement.setObject(1, instance.tenantId);
            statement.setObject(2, instance.instanceId);
            statement.setLong(3, order);
            statement.setString(4, event.name());
            setNullableInt(statement, 5, stepOrder);
            statement.setString(6, detailCode);
            statement.setObject(7, actorId);
            statement.setTimestamp(8, Timestamp.from(now));
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Missing workflow history insert");
            }
        }
        instance.historyCount = order;
        return order;
    }

    private void emitEvent(
            Connection connection,
            InstanceState instance,
            String eventType,
            long sequence,
            WorkflowInstanceState state,
            Integer stepOrder,
            String detailCode,
            Instant now)
            throws SQLException {
        String payload = WorkflowEvents.payload(
                instance.workflowKey, instance.definitionVersion, instance.instanceId, state, stepOrder, detailCode);
        publisher.publish(
                connection,
                instance.tenantId,
                new OutboxMessage(
                        WorkflowEvents.PRODUCER,
                        eventType,
                        WorkflowEvents.EVENT_VERSION,
                        WorkflowEvents.AGGREGATE_TYPE,
                        instance.instanceId.toString(),
                        sequence,
                        payload,
                        now,
                        instance.correlationId,
                        null),
                now);
    }

    private Optional<CompensationRow> selectActiveCompensationForUpdate(Connection connection, InstanceState instance)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_ACTIVE_COMPENSATION_FOR_UPDATE)) {
            statement.setObject(1, instance.tenantId);
            statement.setObject(2, instance.instanceId);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(compensationRow(row)) : Optional.empty();
            }
        }
    }

    private Optional<CompensationRow> selectCompensationForUpdate(
            Connection connection, InstanceState instance, int stepOrder) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_COMPENSATION_FOR_UPDATE)) {
            statement.setObject(1, instance.tenantId);
            statement.setObject(2, instance.instanceId);
            statement.setInt(3, stepOrder);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(compensationRow(row)) : Optional.empty();
            }
        }
    }

    private CompensationRow compensationRow(ResultSet row) throws SQLException {
        WorkflowCompensationStatus status;
        try {
            status = WorkflowCompensationStatus.valueOf(row.getString(7));
        } catch (IllegalArgumentException failure) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_HISTORY_CORRUPT, failure);
        }
        return new CompensationRow(
                row.getObject(1, UUID.class),
                row.getObject(2, UUID.class),
                row.getInt(3),
                row.getString(4),
                row.getString(5),
                row.getInt(6),
                status,
                row.getInt(8),
                row.getInt(9),
                row.getInt(10),
                row.getString(11),
                timestamp(row, 12),
                timestamp(row, 13));
    }

    private void saveCompensation(Connection connection, CompensationRow compensation) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_COMPENSATION)) {
            statement.setString(1, compensation.status.name());
            statement.setInt(2, compensation.attemptCount);
            statement.setString(3, compensation.lastErrorCode);
            setNullableTimestamp(statement, 4, compensation.startedAt);
            setNullableTimestamp(statement, 5, compensation.completedAt);
            statement.setObject(6, compensation.tenantId);
            statement.setObject(7, compensation.instanceId);
            statement.setInt(8, compensation.stepOrder);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Missing workflow compensation update");
            }
        }
    }

    private int countCompensations(Connection connection, InstanceState instance) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(COUNT_COMPENSATIONS)) {
            statement.setObject(1, instance.tenantId);
            statement.setObject(2, instance.instanceId);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) {
                    throw new SQLException("Missing compensation count");
                }
                return row.getInt(1);
            }
        }
    }

    private boolean receiptExists(
            Connection connection, UUID tenantId, UUID instanceId, WorkflowPhase phase, int stepOrder)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_RECEIPT)) {
            statement.setObject(1, tenantId);
            statement.setObject(2, instanceId);
            statement.setString(3, phase.name());
            statement.setInt(4, stepOrder);
            try (ResultSet row = statement.executeQuery()) {
                return row.next();
            }
        }
    }

    private int insertReceipt(Connection connection, ClaimedWorkflowWork work, Instant now) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_RECEIPT)) {
            statement.setObject(1, work.tenantId());
            statement.setObject(2, work.instanceId());
            statement.setString(3, work.phase().name());
            statement.setInt(4, work.stepOrder());
            statement.setInt(5, work.attemptCount());
            statement.setString(6, work.contract());
            statement.setInt(7, work.contractVersion());
            statement.setTimestamp(8, Timestamp.from(now));
            return statement.executeUpdate();
        }
    }

    private boolean leaseMatches(InstanceState instance, ClaimedWorkflowWork work) {
        if (instance.leaseToken == null || !instance.leaseToken.equals(work.leaseToken())) {
            return false;
        }
        if (instance.leaseOwner == null || !instance.leaseOwner.equals(work.leaseOwner())) {
            return false;
        }
        if (!instance.instanceId.equals(work.instanceId()) || !instance.tenantId.equals(work.tenantId())) {
            return false;
        }
        if (work.phase() == WorkflowPhase.STEP) {
            return instance.status == WorkflowInstanceState.RUNNING
                    && instance.currentStepOrder != null
                    && instance.currentStepOrder == work.stepOrder();
        }
        return instance.status == WorkflowInstanceState.COMPENSATING;
    }

    private static void clearLease(InstanceState instance) {
        instance.leaseOwner = null;
        instance.leaseToken = null;
        instance.leaseExpiresAt = null;
        instance.leaseClaimedAt = null;
    }

    private WorkflowInstanceView toView(InstanceState instance) {
        return new WorkflowInstanceView(
                instance.tenantId,
                instance.instanceId,
                instance.workflowKey,
                instance.definitionVersion,
                instance.status,
                instance.currentStepOrder,
                instance.attemptCount,
                instance.correlationId,
                instance.initiatorActorId,
                instance.failureCode,
                instance.compensationTarget,
                instance.leaseOwner,
                instance.leaseExpiresAt,
                instance.nextActionAt,
                instance.version,
                instance.historyCount,
                instance.createdAt,
                instance.updatedAt,
                instance.completedAt);
    }

    private static Duration minDuration(Duration left, Duration right) {
        return left.compareTo(right) <= 0 ? left : right;
    }

    private static WorkflowInstanceState instanceStatus(String value) {
        try {
            return WorkflowInstanceState.valueOf(value);
        } catch (IllegalArgumentException failure) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_HISTORY_CORRUPT, failure);
        }
    }

    private static WorkflowHistoryEvent eventType(String value) {
        try {
            return WorkflowHistoryEvent.valueOf(value);
        } catch (IllegalArgumentException failure) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_HISTORY_CORRUPT, failure);
        }
    }

    private static Integer nullableInt(ResultSet row, int position) throws SQLException {
        int value = row.getInt(position);
        return row.wasNull() ? null : value;
    }

    private static Instant timestamp(ResultSet row, int position) throws SQLException {
        Timestamp value = row.getTimestamp(position);
        return value == null ? null : value.toInstant();
    }

    private static void setNullableInt(PreparedStatement statement, int position, Integer value) throws SQLException {
        if (value == null) {
            statement.setNull(position, java.sql.Types.INTEGER);
        } else {
            statement.setInt(position, value);
        }
    }

    private static void setNullableTimestamp(PreparedStatement statement, int position, Instant value)
            throws SQLException {
        if (value == null) {
            statement.setNull(position, java.sql.Types.TIMESTAMP_WITH_TIMEZONE);
        } else {
            statement.setTimestamp(position, Timestamp.from(value));
        }
    }

    private static void setContext(Connection connection, UUID tenantId, UUID actorId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SET_CONTEXT)) {
            statement.setString(1, tenantId.toString());
            statement.setString(2, actorId.toString());
            statement.execute();
        }
    }

    private static void rollbackQuietly(Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // The original failure remains the actionable signal.
        }
    }

    private static void closeQuietly(Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException ignored) {
            // Closing a qualification connection cannot alter the outcome.
        }
    }

    private <T> T inTenant(UUID tenantId, UUID actorId, TenantWork<T> work) {
        Connection connection = null;
        try {
            connection = dataSource.getConnection();
            if (!connection.getAutoCommit()) {
                throw new SQLException("Ambient transaction refused");
            }
            connection.setAutoCommit(false);
            setContext(connection, tenantId, actorId);
            T result = work.run(connection);
            connection.commit();
            return result;
        } catch (SQLException failure) {
            rollbackQuietly(connection);
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_PERSISTENCE_FAILED, failure);
        } catch (RuntimeException failure) {
            rollbackQuietly(connection);
            throw failure;
        } finally {
            closeQuietly(connection);
        }
    }

    @FunctionalInterface
    private interface TenantWork<T> {
        T run(Connection connection) throws SQLException;
    }

    @FunctionalInterface
    private interface InstanceMutation {
        void apply(Connection connection, InstanceState instance) throws SQLException;
    }

    private record StepRow(
            int stepOrder,
            String stepKey,
            String contract,
            int contractVersion,
            WorkflowStepMode mode,
            int maxAttempts,
            int timeoutSeconds,
            String compensationContract,
            Integer compensationVersion) {}

    private static final class InstanceState {
        private UUID tenantId;
        private UUID instanceId;
        private String workflowKey;
        private int definitionVersion;
        private WorkflowInstanceState status;
        private Integer currentStepOrder;
        private int attemptCount;
        private String inputPayload;
        private UUID correlationId;
        private UUID initiatorActorId;
        private String leaseOwner;
        private UUID leaseToken;
        private Instant leaseExpiresAt;
        private Instant leaseClaimedAt;
        private Instant nextActionAt;
        private String failureCode;
        private WorkflowInstanceState compensationTarget;
        private long version;
        private long historyCount;
        private Instant createdAt;
        private Instant updatedAt;
        private Instant completedAt;

        private void leaseClaims(Instant claimedAt, Instant expiresAt) {
            this.leaseClaimedAt = claimedAt;
            this.leaseExpiresAt = expiresAt;
        }
    }

    private static final class CompensationRow {
        private final UUID tenantId;
        private final UUID instanceId;
        private final int stepOrder;
        private final String stepKey;
        private final String contract;
        private final int contractVersion;
        private WorkflowCompensationStatus status;
        private int attemptCount;
        private final int maxAttempts;
        private final int timeoutSeconds;
        private String lastErrorCode;
        private Instant startedAt;
        private Instant completedAt;

        private CompensationRow(
                UUID tenantId,
                UUID instanceId,
                int stepOrder,
                String stepKey,
                String contract,
                int contractVersion,
                WorkflowCompensationStatus status,
                int attemptCount,
                int maxAttempts,
                int timeoutSeconds,
                String lastErrorCode,
                Instant startedAt,
                Instant completedAt) {
            this.tenantId = tenantId;
            this.instanceId = instanceId;
            this.stepOrder = stepOrder;
            this.stepKey = stepKey;
            this.contract = contract;
            this.contractVersion = contractVersion;
            this.status = status;
            this.attemptCount = attemptCount;
            this.maxAttempts = maxAttempts;
            this.timeoutSeconds = timeoutSeconds;
            this.lastErrorCode = lastErrorCode;
            this.startedAt = startedAt;
            this.completedAt = completedAt;
        }
    }

    private static final class HandlerOutcome {
        private final boolean stale;
        private final boolean duplicate;
        private final String errorCode;
        private final boolean deterministic;

        private HandlerOutcome(boolean stale, boolean duplicate, String errorCode, boolean deterministic) {
            this.stale = stale;
            this.duplicate = duplicate;
            this.errorCode = errorCode;
            this.deterministic = deterministic;
        }

        private static HandlerOutcome stale() {
            return new HandlerOutcome(true, false, null, false);
        }

        private static HandlerOutcome duplicate() {
            return new HandlerOutcome(false, true, null, false);
        }

        private static HandlerOutcome success() {
            return new HandlerOutcome(false, false, null, false);
        }

        private static HandlerOutcome failure(String errorCode, boolean deterministic) {
            return new HandlerOutcome(false, false, errorCode, deterministic);
        }
    }
}
