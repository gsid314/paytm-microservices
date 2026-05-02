package com.paytm.common.events;

import lombok.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data @Builder @AllArgsConstructor @NoArgsConstructor
public class TransferFailedEvent {
    private String        eventId;
    private String        idempotencyKey;
    private String        senderUserId;
    private BigDecimal    amount;
    private String        reason;
    private OffsetDateTime failedAt;
}
