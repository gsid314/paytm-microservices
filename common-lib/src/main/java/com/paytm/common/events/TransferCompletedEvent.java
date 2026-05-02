package com.paytm.common.events;

import lombok.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data @Builder @AllArgsConstructor @NoArgsConstructor
public class TransferCompletedEvent {
    private String        eventId;
    private String        transactionId;
    private String        idempotencyKey;
    private String        senderUserId;
    private String        receiverUserId;
    private String        senderPhone;
    private String        receiverPhone;
    private BigDecimal    amount;
    private String        description;
    private OffsetDateTime completedAt;
}
