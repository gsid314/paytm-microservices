package com.paytm.transaction.kafka;

import com.paytm.common.events.TransferCompletedEvent;
import com.paytm.common.events.TransferFailedEvent;
import com.paytm.transaction.entity.Transaction;
import com.paytm.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import java.util.UUID;

@Component @RequiredArgsConstructor @Slf4j
public class TransactionKafkaConsumer {

    private final TransactionRepository txnRepo;

    @KafkaListener(
        topics      = "paytm.transfer.completed",
        groupId     = "transaction-service",
        concurrency = "5"
    )
    public void onTransferCompleted(TransferCompletedEvent event) {
        if (txnRepo.findByIdempotencyKey(event.getIdempotencyKey()).isPresent()) return;

        txnRepo.save(Transaction.builder()
                .idempotencyKey(event.getIdempotencyKey())
                .senderUserId(UUID.fromString(event.getSenderUserId()))
                .receiverUserId(UUID.fromString(event.getReceiverUserId()))
                .senderPhone(event.getSenderPhone())
                .receiverPhone(event.getReceiverPhone())
                .amount(event.getAmount())
                .type(Transaction.TxnType.WALLET_TRANSFER)
                .status(Transaction.TxnStatus.SUCCESS)
                .description(event.getDescription())
                .build());

        log.info("Recorded successful transfer {}", event.getIdempotencyKey());
    }

    @KafkaListener(
        topics      = "paytm.transfer.failed",
        groupId     = "transaction-service",
        concurrency = "5"
    )
    public void onTransferFailed(TransferFailedEvent event) {
        if (txnRepo.findByIdempotencyKey(event.getIdempotencyKey()).isPresent()) return;

        txnRepo.save(Transaction.builder()
                .idempotencyKey(event.getIdempotencyKey())
                .senderUserId(UUID.fromString(event.getSenderUserId()))
                .amount(event.getAmount())
                .type(Transaction.TxnType.WALLET_TRANSFER)
                .status(Transaction.TxnStatus.FAILED)
                .failureReason(event.getReason())
                .build());

        log.warn("Recorded failed transfer {}: {}", event.getIdempotencyKey(), event.getReason());
    }
}
