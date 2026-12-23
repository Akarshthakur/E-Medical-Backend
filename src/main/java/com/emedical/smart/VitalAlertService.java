package com.emedical.smart;

import com.emedical.record.RecordService.Reading;
import com.emedical.record.VitalType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Compares readings with the vital_limits table. A doctor must review those limits before real use. */
@Service
public class VitalAlertService {

    public record VitalAlert(VitalType type, BigDecimal value, BigDecimal low, BigDecimal high) {
    }

    private final VitalLimitRepository limits;

    public VitalAlertService(VitalLimitRepository limits) {
        this.limits = limits;
    }

    public List<VitalAlert> check(List<Reading> readings) {
        Map<VitalType, VitalLimitEntity> byType = limits.findAll().stream()
                .collect(Collectors.toMap(VitalLimitEntity::getType, Function.identity()));
        return readings.stream()
                .filter(reading -> byType.containsKey(reading.type()))
                .map(reading -> new VitalAlert(reading.type(), reading.value(),
                        byType.get(reading.type()).getMinValue(), byType.get(reading.type()).getMaxValue()))
                .filter(alert -> alert.value().compareTo(alert.low()) < 0
                        || alert.value().compareTo(alert.high()) > 0)
                .toList();
    }
}
