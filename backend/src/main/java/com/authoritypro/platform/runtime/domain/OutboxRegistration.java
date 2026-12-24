package com.authoritypro.platform.runtime.domain;

public record OutboxRegistration(
        String consumerId, String eventType, int eventVersion, OutboxStartingPosition startingPosition) {
    public OutboxRegistration {
        consumerId = OutboxRules.requireContractToken(consumerId, 96);
        eventType = OutboxRules.requireContractToken(eventType, 128);
        if (eventVersion <= 0 || startingPosition == null) {
            throw OutboxRules.invalid();
        }
    }

    public OutboxRegistration(String consumerId, String eventType, int eventVersion) {
        this(consumerId, eventType, eventVersion, OutboxStartingPosition.NEW_EVENTS_ONLY);
    }
}
