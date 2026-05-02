package com.paytm.common.events;

import lombok.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data @Builder @AllArgsConstructor @NoArgsConstructor
public class WalletLoadedEvent {
    private String        eventId;
    private String        transactionId;
    private String        userId;
    private String        phone;
    private BigDecimal    amount;
    private OffsetDateTime loadedAt;
}
