package com.paytm.common.events;

import lombok.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data @Builder @AllArgsConstructor @NoArgsConstructor
public class TransferRequestedEvent {
    private String        eventId;
    private String        idempotencyKey;
    private String        senderUserId;
    private String        receiverIdentifier;
    private BigDecimal    amount;
    private String        description;
    private String        type;
    private OffsetDateTime requestedAt;
}
