package com.paytm.fraud.ml;

import com.paytm.fraud.dto.TransactionEvent;
import com.paytm.fraud.repository.VelocityRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Simple weighted feature risk scorer — no external ML library required.
 *
 * Feature vector (all features normalised to [0, 1]):
 *   f1  amountScore      — how large is the amount relative to the cap
 *   f2  velocityScore    — sender velocity in the last hour
 *   f3  offHoursScore    — binary: is this in the off-hours window
 *   f4  newAccountScore  — binary: new account flag
 *   f5  roundAmountScore — round numbers (1000, 5000…) are more suspicious
 *
 * Final score = sigmoid(w · f) scaled to [0, 100].
 *
 * Weights are intentionally interpretable so they can be tuned via config.
 */
@Component
@RequiredArgsConstructor
public class RiskScoreModel {

    private final VelocityRecordRepository velocityRepo;

    // Feature weights (must sum to ~1.0 for a calibrated output)
    @Value("${fraud.ml.weight.amount:0.35}")
    private double wAmount;

    @Value("${fraud.ml.weight.velocity:0.30}")
    private double wVelocity;

    @Value("${fraud.ml.weight.off-hours:0.10}")
    private double wOffHours;

    @Value("${fraud.ml.weight.new-account:0.15}")
    private double wNewAccount;

    @Value("${fraud.ml.weight.round-amount:0.10}")
    private double wRoundAmount;

    @Value("${fraud.rules.high-amount-threshold:50000}")
    private double amountCap;           // normalise against this

    @Value("${fraud.rules.velocity-max-txns-per-hour:5}")
    private double velocityCap;

    @Value("${fraud.rules.off-hours-start:1}")
    private int offStart;

    @Value("${fraud.rules.off-hours-end:5}")
    private int offEnd;

    @Value("${fraud.rules.new-account-days:7}")
    private int newAccDays;

    @Value("${fraud.velocity-window-hours:1}")
    private int windowHours;

    public Result score(TransactionEvent event) {
        Map<String, Double> features = new LinkedHashMap<>();

        // f1 — amount (capped and normalised)
        double amount = event.getAmount() != null ? event.getAmount().doubleValue() : 0;
        features.put("amountScore", Math.min(1.0, amount / amountCap));

        // f2 — velocity
        LocalDateTime windowStart = LocalDateTime.now().minusHours(windowHours);
        long txnCount = velocityRepo.countBySenderInWindow(event.getSenderId(), windowStart);
        features.put("velocityScore", Math.min(1.0, txnCount / velocityCap));

        // f3 — off-hours
        LocalDateTime ts = event.getCreatedAt() != null ? event.getCreatedAt() : LocalDateTime.now();
        int hour = ts.getHour();
        features.put("offHoursScore", (hour >= offStart && hour < offEnd) ? 1.0 : 0.0);

        // f4 — new account
        Integer ageDays = event.getSenderAccountAgeDays();
        features.put("newAccountScore", (ageDays != null && ageDays < newAccDays) ? 1.0 : 0.0);

        // f5 — round amount (suspicious round multiples: 500, 1000, 5000, 10000…)
        features.put("roundAmountScore", isRoundAmount(amount) ? 1.0 : 0.0);

        // Weighted sum → sigmoid → scale to [0, 100]
        double dot = wAmount     * features.get("amountScore")
                   + wVelocity   * features.get("velocityScore")
                   + wOffHours   * features.get("offHoursScore")
                   + wNewAccount * features.get("newAccountScore")
                   + wRoundAmount * features.get("roundAmountScore");

        double sigmoidRaw = sigmoid(dot * 6 - 2);  // shift so 0.5 weight ≈ score 50
        double score = Math.round(sigmoidRaw * 100.0 * 100.0) / 100.0;

        return new Result(score, featuresToJson(features));
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private static double sigmoid(double x) {
        return 1.0 / (1.0 + Math.exp(-x));
    }

    private static boolean isRoundAmount(double amount) {
        if (amount <= 0) return false;
        return amount % 500 == 0;
    }

    private static String featuresToJson(Map<String, Double> features) {
        StringBuilder sb = new StringBuilder("{");
        features.forEach((k, v) ->
            sb.append("\"").append(k).append("\":").append(String.format("%.4f", v)).append(","));
        if (sb.charAt(sb.length() - 1) == ',') sb.deleteCharAt(sb.length() - 1);
        sb.append("}");
        return sb.toString();
    }

    public record Result(double score, String featuresJson) {}
}
