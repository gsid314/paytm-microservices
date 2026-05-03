package com.paytm.fraud.dto;

import com.paytm.fraud.domain.FraudStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class FraudDecision {
    private FraudStatus  status;
    private BigDecimal   riskScore;
    private List<String> rulesFired;
    private String       mlFeaturesJson;
    private String       reason;
}
