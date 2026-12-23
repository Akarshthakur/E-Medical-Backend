package com.emedical.common;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/** The hospital works in Indian Standard Time, whatever time zone the server uses. */
@Component
public class HospitalTime {

    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private final Clock clock;

    public HospitalTime(Clock clock) {
        this.clock = clock;
    }

    public Instant now() {
        return clock.instant();
    }

    public LocalDate today() {
        return LocalDate.ofInstant(now(), ZONE);
    }
}
