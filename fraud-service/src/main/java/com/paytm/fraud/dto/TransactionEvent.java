package com.paytm.fraud.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Deserialized form of the transaction.completed Kafka event.
 * Fields are lenient — only transactionId, senderId, and amount are required.
 */
@Data
public class TransactionEvent {
    private String        transactionId;
    private String        senderId;
    private String        receiverId;
    private BigDecimal    amount;
    private String        type;             // TRANSFER, TOPUP, etc.
    private LocalDateTime createdAt;
    private Integer       senderAccountAgeDays;  // optional: provided by wallet-service
}
