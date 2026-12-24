package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.InboxOutcome;
import java.sql.Connection;
import java.time.Instant;
import java.util.UUID;

/** Receipt deduplication joins the caller's transaction; effects run only for a new receipt. */
public interface ConsumerInbox {
    InboxOutcome consume(
            Connection connection,
            UUID tenantId,
            String consumer,
            UUID eventId,
            Instant processedAt,
            InboxEffects effects);
}
