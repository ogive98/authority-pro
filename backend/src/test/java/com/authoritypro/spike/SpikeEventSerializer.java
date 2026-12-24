package com.authoritypro.spike;

import org.springframework.modulith.events.core.EventSerializer;

/** Spike-only deterministic serializer; never a production contract. Test scope only. */
public final class SpikeEventSerializer implements EventSerializer {

    @Override
    public Object serialize(Object event) {
        if (!(event instanceof SpikeSettingsChangedEvent settings)) {
            throw new IllegalArgumentException("Unsupported spike event type");
        }
        return settings.wire();
    }

    @Override
    public <T> T deserialize(Object serialized, Class<T> type) {
        if (!SpikeSettingsChangedEvent.class.equals(type) || !(serialized instanceof String text)) {
            throw new IllegalArgumentException("Unsupported spike event payload");
        }
        return type.cast(SpikeSettingsChangedEvent.parse(text));
    }
}
