package com.authoritypro.platform.runtime.application;

import java.util.List;
import java.util.UUID;

public record PublicationReceipt(UUID eventId, List<String> consumers) {
    public PublicationReceipt {
        if (eventId == null || consumers == null || consumers.isEmpty()) {
            throw new IllegalArgumentException("OUTBOX_INPUT_INVALID");
        }
        consumers = List.copyOf(consumers);
    }
}
