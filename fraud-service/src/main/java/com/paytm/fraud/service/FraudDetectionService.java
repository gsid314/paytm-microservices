package com.paytm.fraud.service;

import com.paytm.fraud.domain.FraudCase;
import com.paytm.fraud.domain.FraudStatus;
import com.paytm.fraud.domain.VelocityRecord;
import com.paytm.fraud.dto.FraudDecision;
import com.paytm.fraud.dto.TransactionEvent;
import com.paytm.fraud.ml.RiskScoreModel;
import com.paytm.fraud.repository.FraudCaseRepository;
import com.paytm.fraud.repository.VelocityRecordRepository;
import com.paytm.fraud.rules.FraudRule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class FraudDetectionService {

    private final List<FraudRule>            rules;   // Spring auto-collects all FraudRule beans
    private final RiskScoreModel             model;
    private final FraudCaseRepository        caseRepo;
    private final VelocityRecordRepository   velocityRepo;
    private final KafkaTemplate<String, String> kafka;

    @Value("${fraud.ml.confirm-threshold:70.0}")
    private double confirmThreshold;

    @Value("${fraud.velocity-window-hours:1}")
    private int velocityWindowHours;

    // ────────────────────────────────────────────────────────────────
    //  Main entry point
    // ────────────────────────────────────────────────────────────────
    @Transactional
    public FraudDecision evaluate(TransactionEvent event) {

        // Idempotency guard
        if (caseRepo.existsByTransactionId(event.getTransactionId())) {
            log.info("Already evaluated txn={}", event.getTransactionId());
            FraudCase existing = caseRepo.findByTransactionId(event.getTransactionId()).orElseThrow();
            return FraudDecision.builder()
                .status(existing.getStatus())
                .riskScore(existing.getRiskScore())
                .rulesFired(List.of(existing.getRulesFired() != null ? existing.getRulesFired().split(",") : new String[0]))
                .reason(existing.getDecisionReason())
                .build();
        }

        // 1. Record in velocity window (before running rules so self-count is included)
        VelocityRecord vr = new VelocityRecord();
        vr.setUserId(event.getSenderId());
        vr.setTransactionId(event.getTransactionId());
        vr.setAmount(event.getAmount());
        velocityRepo.save(vr);

        // 2. Run all rules
        List<FraudRule.RuleResult> results = rules.stream()
            .map(r -> r.evaluate(event))
            .toList();

        List<String> firedNames = new java.util.ArrayList<>();
        for (int i = 0; i < rules.size(); i++) {
            if (results.get(i).fired()) firedNames.add(rules.get(i).name());
        }

        // 3. ML risk score
        RiskScoreModel.Result mlResult = model.score(event);
        double score = mlResult.score();

        // 4. Rule boost: each fired rule adds its contribution % to the ML score (capped at 100)
        double ruleBoost = results.stream()
            .filter(FraudRule.RuleResult::fired)
            .mapToDouble(FraudRule.RuleResult::riskContribution)
            .sum();
        score = Math.min(100.0, score + ruleBoost * 0.3);  // rules contribute 30% of their signal
        score = Math.round(score * 100.0) / 100.0;

        // 5. Decision
        FraudStatus status = score >= confirmThreshold ? FraudStatus.CONFIRMED : FraudStatus.CLEARED;

        String ruleReasons = results.stream()
            .filter(FraudRule.RuleResult::fired)
            .map(FraudRule.RuleResult::reason)
            .reduce("", (a, b) -> a.isEmpty() ? b : a + "; " + b);

        String reason = status == FraudStatus.CONFIRMED
            ? "Score " + score + " >= threshold " + confirmThreshold + ". " + ruleReasons
            : "Score " + score + " < threshold " + confirmThreshold + ". Transaction cleared.";

        // 6. Persist
        FraudCase fc = new FraudCase();
        fc.setTransactionId(event.getTransactionId());
        fc.setSenderId(event.getSenderId());
        fc.setReceiverId(event.getReceiverId());
        fc.setAmount(event.getAmount());
        fc.setRiskScore(BigDecimal.valueOf(score));
        fc.setStatus(status);
        fc.setRulesFired(String.join(",", firedNames));
        fc.setMlFeatures(mlResult.featuresJson());
        fc.setDecisionReason(reason.length() > 498 ? reason.substring(0, 498) : reason);
        caseRepo.save(fc);

        // 7. Emit event if confirmed
        if (status == FraudStatus.CONFIRMED) {
            String payload = "{\"transactionId\":\"" + event.getTransactionId()
                + "\",\"senderId\":\"" + event.getSenderId()
                + "\",\"amount\":" + event.getAmount()
                + ",\"riskScore\":" + score + "}";
            kafka.send("transaction.fraud_confirmed", event.getTransactionId(), payload);
            log.warn("FRAUD CONFIRMED txn={} sender={} score={}", event.getTransactionId(), event.getSenderId(), score);
        } else {
            log.info("Transaction cleared txn={} score={}", event.getTransactionId(), score);
        }

        return FraudDecision.builder()
            .status(status)
            .riskScore(BigDecimal.valueOf(score))
            .rulesFired(firedNames)
            .mlFeaturesJson(mlResult.featuresJson())
            .reason(reason)
            .build();
    }

    // ────────────────────────────────────────────────────────────────
    //  Housekeeping — purge old velocity records every 30 minutes
    // ────────────────────────────────────────────────────────────────
    @Scheduled(fixedDelay = 30 * 60 * 1000)
    @Transactional
    public void purgeVelocityWindow() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(velocityWindowHours + 1);
        velocityRepo.deleteOlderThan(cutoff);
        log.debug("Velocity window purged before {}", cutoff);
    }

    // ────────────────────────────────────────────────────────────────
    //  Query helpers
    // ────────────────────────────────────────────────────────────────
    public List<FraudCase> getConfirmedCases() {
        return caseRepo.findByStatusOrderByCreatedAtDesc(FraudStatus.CONFIRMED);
    }

    public List<FraudCase> getAllCases() {
        return caseRepo.findAll();
    }
}
