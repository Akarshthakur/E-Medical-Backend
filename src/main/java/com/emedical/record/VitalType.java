package com.emedical.record;

import java.math.BigDecimal;

/** The range is what a human body can have at all. It only catches typing mistakes. */
public enum VitalType {
    BP_SYSTOLIC(40, 300),
    BP_DIASTOLIC(20, 200),
    PULSE(20, 250),
    OXYGEN(40, 100),
    TEMPERATURE(30, 45);

    private final BigDecimal lowest;
    private final BigDecimal highest;

    VitalType(int lowest, int highest) {
        this.lowest = BigDecimal.valueOf(lowest);
        this.highest = BigDecimal.valueOf(highest);
    }

    public boolean isPossible(BigDecimal value) {
        return value.compareTo(lowest) >= 0 && value.compareTo(highest) <= 0;
    }
}
