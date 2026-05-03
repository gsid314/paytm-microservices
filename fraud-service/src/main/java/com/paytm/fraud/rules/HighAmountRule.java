package com.paytm.fraud.rules;

import com.paytm.fraud.dto.TransactionEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Flags any single transaction above a configured INR threshold.
 * Risk contribution scales with how far above the threshold the amount is.
 */
@Component
public class HighAmountRule implements FraudRule {

    @Value("${fraud.rules.high-amount-threshold:50000}")
    private BigDecimal threshold;

    @Override
    public String name() { return "HIGH_AMOUNT"; }

    @Override
    public RuleResult evaluate(TransactionEvent event) {
        if (event.getAmount() == null) return RuleResult.pass();

        if (event.getAmount().compareTo(threshold) > 0) {
            // Contribution: base 30, plus up to 20 more for very large amounts
            double ratio       = event.getAmount().doubleValue() / threshold.doubleValue();
            double contribution = Math.min(50.0, 30.0 + (ratio - 1) * 10.0);
            return RuleResult.flag(contribution,
                "Amount ₹" + event.getAmount() + " exceeds threshold ₹" + threshold);
        }
        return RuleResult.pass();
    }
}
