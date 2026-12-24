package com.authoritypro.platform.runtime.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Explicit immutable allowlist: consumers cannot self-register at runtime. */
public final class OutboxConsumerRegistry {
    private record Contract(String eventType, int eventVersion) {}

    private final Map<Contract, List<String>> consumersByContract;
    private final Set<String> consumerIds;

    private OutboxConsumerRegistry(Map<Contract, List<String>> consumersByContract, Set<String> consumerIds) {
        this.consumersByContract = consumersByContract;
        this.consumerIds = consumerIds;
    }

    public static OutboxConsumerRegistry of(Collection<OutboxRegistration> registrations) {
        if (registrations == null) {
            throw OutboxRules.invalid();
        }
        Map<Contract, List<String>> consumersByContract = new LinkedHashMap<>();
        Set<String> consumerIds = new HashSet<>();
        for (OutboxRegistration registration : registrations) {
            if (registration == null) {
                throw OutboxRules.invalid();
            }
            consumerIds.add(registration.consumerId());
            Contract contract = new Contract(registration.eventType(), registration.eventVersion());
            List<String> registered = consumersByContract.computeIfAbsent(contract, ignored -> new ArrayList<>());
            if (registered.contains(registration.consumerId())) {
                throw OutboxRules.invalid();
            }
            registered.add(registration.consumerId());
        }
        Map<Contract, List<String>> immutable = new LinkedHashMap<>();
        consumersByContract.forEach((contract, consumers) -> immutable.put(contract, List.copyOf(consumers)));
        return new OutboxConsumerRegistry(Map.copyOf(immutable), Set.copyOf(consumerIds));
    }

    public List<String> requireConsumers(String eventType, int eventVersion) {
        List<String> consumers = consumersByContract.get(new Contract(eventType, eventVersion));
        if (consumers == null || consumers.isEmpty()) {
            throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_CONSUMER_UNREGISTERED);
        }
        return consumers;
    }

    public boolean containsConsumer(String consumerId) {
        return consumerId != null && consumerIds.contains(consumerId);
    }

    public List<String> consumers() {
        return consumerIds.stream().sorted().toList();
    }

    public void validateDelivery(ClaimedOutboxDelivery delivery) {
        if (delivery == null
                || !containsConsumer(delivery.consumer())
                || !consumersByContract
                        .getOrDefault(new Contract(delivery.eventType(), delivery.eventVersion()), List.of())
                        .contains(delivery.consumer())
                || delivery.tenantId() == null
                || delivery.eventId() == null
                || delivery.leaseToken() == null
                || delivery.aggregateType() == null
                || delivery.aggregateId() == null
                || delivery.payload() == null
                || delivery.payload().isEmpty()
                || delivery.payload().getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                        > OutboxRules.MAX_PAYLOAD_BYTES) {
            throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_CONSUMER_CONTRACT_VIOLATION);
        }
    }
}
