package com.authoritypro.spike;

/** Spike-only technical event for the tenant-settings scenario. Test scope only. */
public record SpikeSettingsChangedEvent(String aggregateId, long sequence, String value) {

    public SpikeSettingsChangedEvent {
        if (aggregateId == null || aggregateId.isBlank() || sequence <= 0 || value == null) {
            throw new IllegalArgumentException("Invalid spike event");
        }
    }

    public String wire() {
        return "v1|" + aggregateId + "|" + sequence + "|" + value;
    }

    public static SpikeSettingsChangedEvent parse(String wire) {
        if (wire == null) {
            throw new IllegalArgumentException("Missing spike event");
        }
        String[] parts = wire.split("\\|", 4);
        if (parts.length != 4 || !"v1".equals(parts[0])) {
            throw new IllegalArgumentException("Invalid spike event wire form");
        }
        return new SpikeSettingsChangedEvent(parts[1], Long.parseLong(parts[2]), parts[3]);
    }
}
