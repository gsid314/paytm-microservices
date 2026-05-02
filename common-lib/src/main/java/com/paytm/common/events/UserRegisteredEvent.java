package com.paytm.common.events;

import lombok.*;
import java.time.OffsetDateTime;

@Data @Builder @AllArgsConstructor @NoArgsConstructor
public class UserRegisteredEvent {
    private String        eventId;
    private String        userId;
    private String        phone;
    private String        email;
    private String        fullName;
    private OffsetDateTime registeredAt;
}
