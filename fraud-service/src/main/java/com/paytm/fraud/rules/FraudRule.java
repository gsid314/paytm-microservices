package com.paytm.fraud.rules;

import com.paytm.fraud.dto.TransactionEvent;

/**
 * A single deterministic fraud rule.
 * Returns a RuleResult containing whether the rule fired and a risk contribution (0–100).
 */
public interface FraudRule {

    String name();

    RuleResult evaluate(TransactionEvent event);

    record RuleResult(boolean fired, double riskContribution, String reason) {
        static RuleResult pass() {
            return new RuleResult(false, 0, "");
        }
        static RuleResult flag(double contribution, String reason) {
            return new RuleResult(true, contribution, reason);
        }
    }
}
