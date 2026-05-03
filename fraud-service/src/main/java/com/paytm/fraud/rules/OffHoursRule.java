package com.paytm.fraud.rules;

import com.paytm.fraud.dto.TransactionEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Flags transactions occurring between configured off-hours (default 1 AM – 5 AM).
 * Late-night transfers have a higher base fraud rate in retail payments data.
 */
@Component
public class OffHoursRule implements FraudRule {

    @Value("${fraud.rules.off-hours-start:1}")
    private int offHoursStart;

    @Value("${fraud.rules.off-hours-end:5}")
    private int offHoursEnd;

    @Override
    public String name() { return "OFF_HOURS"; }

    @Override
    public RuleResult evaluate(TransactionEvent event) {
        LocalDateTime ts = event.getCreatedAt() != null ? event.getCreatedAt() : LocalDateTime.now();
        int hour = ts.getHour();

        if (hour >= offHoursStart && hour < offHoursEnd) {
            return RuleResult.flag(15.0,
                "Transaction at " + hour + ":xx is within off-hours window (" +
                offHoursStart + ":00–" + offHoursEnd + ":00)");
        }
        return RuleResult.pass();
    }
}
