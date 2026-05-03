package com.paytm.fraud.rules;

import com.paytm.fraud.dto.TransactionEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Flags accounts that are newly created (age < N days) AND sending a large amount.
 * Combination of new account + large value is a classic fraud pattern.
 */
@Component
public class NewAccountLargeAmountRule implements FraudRule {

    @Value("${fraud.rules.new-account-days:7}")
    private int newAccountDays;

    @Value("${fraud.rules.new-account-amount-threshold:10000}")
    private BigDecimal amountThreshold;

    @Override
    public String name() { return "NEW_ACCOUNT_LARGE_AMOUNT"; }

    @Override
    public RuleResult evaluate(TransactionEvent event) {
        Integer ageDays = event.getSenderAccountAgeDays();
        if (ageDays == null) return RuleResult.pass();  // unknown age — skip

        if (ageDays < newAccountDays && event.getAmount() != null
                && event.getAmount().compareTo(amountThreshold) > 0) {
            return RuleResult.flag(25.0,
                "Account age " + ageDays + " days (< " + newAccountDays +
                ") sending ₹" + event.getAmount() + " (> ₹" + amountThreshold + ")");
        }
        return RuleResult.pass();
    }
}
