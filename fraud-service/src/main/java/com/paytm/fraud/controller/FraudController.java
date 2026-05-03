package com.paytm.fraud.controller;

import com.paytm.fraud.domain.FraudCase;
import com.paytm.fraud.dto.FraudDecision;
import com.paytm.fraud.dto.TransactionEvent;
import com.paytm.fraud.service.FraudDetectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/fraud")
@RequiredArgsConstructor
public class FraudController {

    private final FraudDetectionService fraudService;

    /** Health check */
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "fraud-service");
    }

    /** Manually submit a transaction for fraud evaluation (testing / backfill) */
    @PostMapping("/evaluate")
    public FraudDecision evaluate(@RequestBody TransactionEvent event) {
        return fraudService.evaluate(event);
    }

    /** List all confirmed fraud cases */
    @GetMapping("/cases/confirmed")
    public List<FraudCase> confirmedCases() {
        return fraudService.getConfirmedCases();
    }

    /** List all cases (confirmed + cleared) */
    @GetMapping("/cases")
    public List<FraudCase> allCases() {
        return fraudService.getAllCases();
    }
}
