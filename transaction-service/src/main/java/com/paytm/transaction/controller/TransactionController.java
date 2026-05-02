package com.paytm.transaction.controller;

import com.paytm.common.dto.ApiResponse;
import com.paytm.transaction.entity.Transaction;
import com.paytm.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionRepository txnRepo;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<Transaction>>> getHistory(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to) {
        return ResponseEntity.ok(ApiResponse.ok(
                txnRepo.findByUserId(userId, from, to, PageRequest.of(page, Math.min(size, 100)))));
    }

    /** Poll this to check async transfer status */
    @GetMapping("/status/{idempotencyKey}")
    public ResponseEntity<ApiResponse<Transaction>> getStatus(
            @PathVariable String idempotencyKey) {
        return txnRepo.findByIdempotencyKey(idempotencyKey)
                .map(t  -> ResponseEntity.ok(ApiResponse.ok(t)))
                .orElse(ResponseEntity.ok(ApiResponse.ok("PROCESSING", null)));
    }
}
