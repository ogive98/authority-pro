package com.authoritypro.platform.runtime.domain;

/** Single approved misfire policy: overdue schedules run once at the next tick and coalesce. */
public enum SchedulerMisfirePolicy {
    COALESCE_RUN_ONCE_ON_RECOVERY
}
