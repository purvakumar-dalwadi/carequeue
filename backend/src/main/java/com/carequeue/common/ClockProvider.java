package com.carequeue.common;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/**
 * Provides UTC instants and clinic-timezone dates from a single injectable clock.
 */
@Component
public class ClockProvider {

    private final Clock clock;

    public ClockProvider() {
        this(Clock.systemUTC());
    }

    public ClockProvider(Clock clock) {
        this.clock = clock;
    }

    public Clock clock() {
        return clock;
    }

    public Instant instant() {
        return Instant.now(clock);
    }

    public LocalDate today(ZoneId clinicZone) {
        return LocalDate.now(clock.withZone(clinicZone));
    }
}
