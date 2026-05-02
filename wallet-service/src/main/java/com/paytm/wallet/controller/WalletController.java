package com.paytm.wallet.controller;

import com.paytm.common.dto.ApiResponse;
import com.paytm.common.events.TransferRequestedEvent;
import com.paytm.wallet.service.WalletService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallet")
@RequiredArgsConstructor
@Slf4j
public class WalletController {

    private final WalletService walletService;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @GetMapping("/balance")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getBalance(
            @RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "balance", walletService.getBalance(userId),
                "currency", "INR"
        )));
    }

    /**
     * ASYNC transfer — returns 202 immediately.
     * Client polls GET /api/v1/transactions/status/{idempotencyKey} for result.
     */
    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<Map<String, String>>> transfer(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody TransferRequest request) {

        kafkaTemplate.send("paytm.transfer.requested", request.getIdempotencyKey(),
                TransferRequestedEvent.builder()
                        .eventId(UUID.randomUUID().toString())
                        .idempotencyKey(request.getIdempotencyKey())
                        .senderUserId(userId.toString())
                        .receiverIdentifier(request.getReceiverIdentifier())
                        .amount(request.getAmount())
                        .description(request.getDescription())
                        .type("WALLET_TRANSFER")
                        .requestedAt(OffsetDateTime.now())
                        .build());

        return ResponseEntity.accepted().body(ApiResponse.ok(
                "Transfer queued", Map.of(
                        "idempotencyKey", request.getIdempotencyKey(),
                        "status", "PROCESSING"
                )));
    }

    @Data
    static class TransferRequest {
        @NotBlank private String idempotencyKey;
        @NotBlank private String receiverIdentifier;
        @NotNull @DecimalMin("1.00") @DecimalMax("100000.00") private BigDecimal amount;
        private String description;
    }
}
