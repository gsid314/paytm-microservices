package com.paytm.wallet.service;

import com.paytm.common.events.*;
import com.paytm.common.exception.*;
import com.paytm.wallet.entity.Wallet;
import com.paytm.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Service @RequiredArgsConstructor @Slf4j
public class WalletService {

    private final WalletRepository walletRepo;
    private final FraudDetectionService fraudService;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.wallet.max-balance}")         private BigDecimal maxBalance;
    @Value("${app.wallet.max-single-transfer}") private BigDecimal maxTransfer;

    // ── Create wallet on user registration ───────────────────────────────────

    @Transactional
    public void createWallet(UserRegisteredEvent event) {
        if (walletRepo.findByUserId(UUID.fromString(event.getUserId())).isPresent()) {
            log.warn("Wallet already exists for user {}", event.getUserId());
            return;
        }
        walletRepo.save(Wallet.builder()
                .userId(UUID.fromString(event.getUserId()))
                .phone(event.getPhone())
                .balance(0L)
                .build());
        log.info("Created wallet for user {}", event.getUserId());
    }

    // ── Get balance ───────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public BigDecimal getBalance(UUID userId) {
        return paiseToBigDecimal(findWallet(userId).getBalance());
    }

    // ── Process transfer from Kafka ───────────────────────────────────────────

    @Retryable(
        retryFor    = ObjectOptimisticLockingFailureException.class,
        maxAttempts = 3,
        backoff     = @Backoff(delay = 100, multiplier = 2)
    )
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void processTransfer(TransferRequestedEvent event) {
        log.info("Processing transfer key={}", event.getIdempotencyKey());

        long amountPaise = bigDecimalToPaise(event.getAmount());

        Wallet senderWallet = walletRepo.findByUserId(UUID.fromString(event.getSenderUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Sender wallet not found"));

        Wallet receiverWallet = walletRepo.findByPhone(event.getReceiverIdentifier())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Receiver not found: " + event.getReceiverIdentifier()));

        // Fraud check (Redis-based, <1ms)
        fraudService.checkTransfer(event.getSenderUserId(), event.getAmount());

        // Validations
        if (senderWallet.getUserId().equals(receiverWallet.getUserId()))
            throw new PaymentException("Cannot transfer to yourself");
        if (event.getAmount().compareTo(maxTransfer) > 0)
            throw new PaymentException("Exceeds max single transfer limit of ₹" + maxTransfer);
        if (senderWallet.getBalance() < amountPaise)
            throw new InsufficientFundsException("Insufficient wallet balance");
        if (receiverWallet.getBalance() + amountPaise > bigDecimalToPaise(maxBalance))
            throw new PaymentException("Would exceed receiver's wallet limit");

        // Atomic debit + credit
        senderWallet.setBalance(senderWallet.getBalance() - amountPaise);
        receiverWallet.setBalance(receiverWallet.getBalance() + amountPaise);
        walletRepo.save(senderWallet);
        walletRepo.save(receiverWallet);

        // Publish success — transaction-service and notification-service will consume
        kafkaTemplate.send("paytm.transfer.completed", event.getIdempotencyKey(),
                TransferCompletedEvent.builder()
                        .eventId(UUID.randomUUID().toString())
                        .transactionId(UUID.randomUUID().toString())
                        .idempotencyKey(event.getIdempotencyKey())
                        .senderUserId(event.getSenderUserId())
                        .receiverUserId(receiverWallet.getUserId().toString())
                        .senderPhone(senderWallet.getPhone())
                        .receiverPhone(receiverWallet.getPhone())
                        .amount(event.getAmount())
                        .description(event.getDescription())
                        .completedAt(OffsetDateTime.now())
                        .build());

        log.info("Transfer SUCCESS {} → {} ₹{}",
                senderWallet.getPhone(), receiverWallet.getPhone(), event.getAmount());
    }

    // ── Handle failure ────────────────────────────────────────────────────────

    public void handleTransferFailure(TransferRequestedEvent event, Exception ex) {
        log.error("Transfer FAILED key={}: {}", event.getIdempotencyKey(), ex.getMessage());
        kafkaTemplate.send("paytm.transfer.failed", event.getIdempotencyKey(),
                TransferFailedEvent.builder()
                        .eventId(UUID.randomUUID().toString())
                        .idempotencyKey(event.getIdempotencyKey())
                        .senderUserId(event.getSenderUserId())
                        .amount(event.getAmount())
                        .reason(ex.getMessage())
                        .failedAt(OffsetDateTime.now())
                        .build());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Wallet findWallet(UUID userId) {
        return walletRepo.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));
    }

    public static long bigDecimalToPaise(BigDecimal inr) {
        return inr.multiply(BigDecimal.valueOf(100)).longValueExact();
    }

    public static BigDecimal paiseToBigDecimal(long paise) {
        return BigDecimal.valueOf(paise, 2);
    }
}
