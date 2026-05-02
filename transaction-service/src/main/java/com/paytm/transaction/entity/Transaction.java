package com.paytm.transaction.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "transactions",
    indexes = {
        @Index(name = "idx_txn_sender",   columnList = "sender_user_id, created_at DESC"),
        @Index(name = "idx_txn_receiver", columnList = "receiver_user_id, created_at DESC"),
        @Index(name = "idx_idempotency",  columnList = "idempotency_key", unique = true)
    }
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Transaction {

    @Id @UuidGenerator
    private UUID id;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "sender_user_id")
    private UUID senderUserId;

    @Column(name = "receiver_user_id")
    private UUID receiverUserId;

    @Column(name = "sender_phone")
    private String senderPhone;

    @Column(name = "receiver_phone")
    private String receiverPhone;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TxnType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TxnStatus status;

    private String description;

    @Column(name = "failure_reason")
    private String failureReason;

    @Builder.Default
    @Column(name = "created_at", updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    public enum TxnType   { WALLET_TRANSFER, UPI_SEND, BANK_LOAD, BANK_WITHDRAW }
    public enum TxnStatus { PENDING, SUCCESS, FAILED }
}
