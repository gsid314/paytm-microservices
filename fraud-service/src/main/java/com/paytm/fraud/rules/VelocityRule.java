package com.paytm.fraud.rules;

import com.paytm.fraud.dto.TransactionEvent;
import com.paytm.fraud.repository.VelocityRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Flags a sender who has made more than N transactions within the past hour.
 * High-volume rapid-fire transfers are a strong indicator of account takeover.
 */
@Component
@RequiredArgsConstructor
public class VelocityRule implements FraudRule {

    private final VelocityRecordRepository velocityRepo;

    @Value("${fraud.rules.velocity-max-txns-per-hour:5}")
    private int maxTxnsPerHour;

    @Value("${fraud.velocity-window-hours:1}")
    private int windowHours;

    @Override
    public String name() { return "VELOCITY"; }

    @Override
    public RuleResult evaluate(TransactionEvent event) {
        LocalDateTime windowStart = LocalDateTime.now().minusHours(windowHours);
        long count = velocityRepo.countBySenderInWindow(event.getSenderId(), windowStart);

        if (count >= maxTxnsPerHour) {
            // Contribution: 25 base, +5 for every extra txn above limit (max 50)
            double contribution = Math.min(50.0, 25.0 + (count - maxTxnsPerHour) * 5.0);
            return RuleResult.flag(contribution,
                "Sender " + event.getSenderId() + " made " + count +
                " transactions in the last " + windowHours + " hour(s), limit is " + maxTxnsPerHour);
        }
        return RuleResult.pass();
    }
}
