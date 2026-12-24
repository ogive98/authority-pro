package com.authoritypro.platform.runtime.domain;

public enum OutboxDeliveryStatus {
    PENDING,
    LEASED,
    PARKED,
    COMPLETED
}
