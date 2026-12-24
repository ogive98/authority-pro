package com.authoritypro.spike;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.config.EventPublicationAutoConfiguration;
import org.springframework.modulith.events.core.DefaultEventPublicationRegistry;
import org.springframework.modulith.events.core.EventPublicationRegistry;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.modulith.events.core.EventSerializer;
import org.springframework.modulith.events.core.PublicationTargetIdentifier;
import org.springframework.modulith.events.core.TargetEventPublication;

/**
 * Spike-only option 1 candidate (Spring Modulith 2.1.3 JDBC event publication) wired through its
 * own auto-configuration classes against the disposable spike database. Test scope only.
 */
final class Option1Spike implements AutoCloseable {

    static final PublicationTargetIdentifier PROJECTION =
            PublicationTargetIdentifier.of(SpikeDatabase.CONSUMER_PROJECTION);
    static final PublicationTargetIdentifier AUDIT = PublicationTargetIdentifier.of(SpikeDatabase.CONSUMER_AUDIT);

    private final AnnotationConfigApplicationContext context;
    private final EventPublicationRepository repository;

    Option1Spike(SpikeDatabase db) {
        AnnotationConfigApplicationContext created = new AnnotationConfigApplicationContext();
        created.getEnvironment()
                .getPropertySources()
                .addFirst(new MapPropertySource(
                        "adr0006-spike",
                        Map.of(
                                "spring.modulith.events.jdbc.schema",
                                "spike",
                                "spring.modulith.events.jdbc.schema-initialization.enabled",
                                "false",
                                "spring.modulith.events.jdbc.use-legacy-structure",
                                "false")));
        created.registerBean(DataSource.class, db::runtimeDataSource);
        created.registerBean(JdbcTemplate.class, () -> new JdbcTemplate(db.runtimeDataSource()));
        created.registerBean(EventSerializer.class, SpikeEventSerializer::new);
        try {
            @SuppressWarnings("unchecked")
            Class<Object> jdbcAutoConfiguration = (Class<Object>)
                    Class.forName("org.springframework.modulith.events.jdbc.JdbcEventPublicationAutoConfiguration");
            created.registerBean("jdbcEventPublicationAutoConfiguration", jdbcAutoConfiguration);
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("SPIKE_OPTION1_AUTOCONFIGURATION_MISSING", exception);
        }
        created.register(EventPublicationAutoConfiguration.class);
        created.refresh();
        this.context = created;
        this.repository = created.getBean(EventPublicationRepository.class);
    }

    DefaultEventPublicationRegistry newRegistry() {
        return new DefaultEventPublicationRegistry(repository, Clock.systemUTC());
    }

    EventPublicationRegistry registry() {
        return context.getBean(EventPublicationRegistry.class);
    }

    SpikeSettingsChangedEvent produce(
            SpikeDatabase db,
            UUID tenantId,
            UUID userId,
            String settingKey,
            String newValue,
            Instant now,
            DefaultEventPublicationRegistry producer,
            boolean faultBeforeCommit) {
        return db.inTenant(tenantId, userId, jdbc -> {
            List<Object[]> previous = jdbc.query(
                    "SELECT setting_value, revision, aggregate_sequence FROM spike.tenant_settings "
                            + "WHERE setting_key = ? FOR UPDATE",
                    (rs, n) -> new Object[] {
                        rs.getString("setting_value"), rs.getLong("revision"), rs.getLong("aggregate_sequence")
                    },
                    settingKey);
            String oldValue = previous.isEmpty() ? null : (String) previous.get(0)[0];
            long revision = previous.isEmpty() ? 1 : (Long) previous.get(0)[1] + 1;
            long sequence = previous.isEmpty() ? 1 : (Long) previous.get(0)[2] + 1;
            if (previous.isEmpty()) {
                jdbc.update(
                        "INSERT INTO spike.tenant_settings (tenant_id, setting_key, setting_value, revision, "
                                + "aggregate_sequence, updated_by, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                        tenantId,
                        settingKey,
                        newValue,
                        revision,
                        sequence,
                        userId,
                        Timestamp.from(now));
            } else {
                jdbc.update(
                        "UPDATE spike.tenant_settings SET setting_value = ?, revision = ?, aggregate_sequence = ?, "
                                + "updated_by = ?, updated_at = ? WHERE tenant_id = ? AND setting_key = ?",
                        newValue,
                        revision,
                        sequence,
                        userId,
                        Timestamp.from(now),
                        tenantId,
                        settingKey);
            }
            jdbc.update(
                    "INSERT INTO spike.settings_history (tenant_id, setting_key, revision, old_value, new_value, "
                            + "actor_id, occurred_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    tenantId,
                    settingKey,
                    revision,
                    oldValue,
                    newValue,
                    userId,
                    Timestamp.from(now));
            SpikeSettingsChangedEvent event = new SpikeSettingsChangedEvent(settingKey, sequence, newValue);
            producer.store(event, Stream.of(PROJECTION, AUDIT));
            if (faultBeforeCommit) {
                throw new IllegalStateException("SPIKE_FAULT_BEFORE_COMMIT");
            }
            return event;
        });
    }

    List<TargetEventPublication> incomplete(
            SpikeDatabase db, DefaultEventPublicationRegistry registry, UUID tenantId, UUID userId) {
        return db.inTenant(tenantId, userId, jdbc -> List.copyOf(registry.findIncompletePublications()));
    }

    List<TargetEventPublication> incompleteWithoutTenant(SpikeDatabase db, DefaultEventPublicationRegistry registry) {
        return db.withoutTenant(jdbc -> List.copyOf(registry.findIncompletePublications()));
    }

    void markCompleted(
            SpikeDatabase db,
            DefaultEventPublicationRegistry registry,
            UUID tenantId,
            UUID userId,
            TargetEventPublication publication) {
        db.inTenant(tenantId, userId, jdbc -> {
            registry.markCompleted(publication.getEvent(), publication.getTargetIdentifier());
            return null;
        });
    }

    void markFailed(
            SpikeDatabase db,
            DefaultEventPublicationRegistry producer,
            UUID tenantId,
            UUID userId,
            Object event,
            PublicationTargetIdentifier target) {
        db.inTenant(tenantId, userId, jdbc -> {
            producer.markFailed(event, target);
            return null;
        });
    }

    static TargetEventPublication target(
            List<TargetEventPublication> publications, String aggregateId, long sequence, String listener) {
        return publications.stream()
                .filter(publication ->
                        publication.getTargetIdentifier().getValue().equals(listener))
                .filter(publication -> {
                    SpikeSettingsChangedEvent event = (SpikeSettingsChangedEvent) publication.getEvent();
                    return event.aggregateId().equals(aggregateId) && event.sequence() == sequence;
                })
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("SPIKE_PUBLICATION_NOT_FOUND"));
    }

    static SpikeSettingsChangedEvent eventOf(TargetEventPublication publication) {
        return (SpikeSettingsChangedEvent) publication.getEvent();
    }

    @Override
    public void close() {
        context.close();
    }
}
