package com.paytm.notification.kafka;

import com.paytm.common.events.*;
import com.paytm.notification.service.SmsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component @RequiredArgsConstructor @Slf4j
public class NotificationKafkaConsumer {

    private final SmsService smsService;

    @KafkaListener(
        topics  = "paytm.user.registered",
        groupId = "notification-service"
    )
    public void onUserRegistered(UserRegisteredEvent event) {
        smsService.send(event.getPhone(),
                "Welcome to Paytm, " + event.getFullName() + "! Your wallet is ready.");
    }

    @KafkaListener(
        topics      = "paytm.transfer.completed",
        groupId     = "notification-service",
        concurrency = "5"
    )
    public void onTransferCompleted(TransferCompletedEvent event) {
        smsService.send(event.getSenderPhone(),
                String.format("₹%.2f sent to %s successfully. Ref: %s",
                        event.getAmount(),
                        event.getReceiverPhone(),
                        event.getIdempotencyKey().substring(0, 8)));

        smsService.send(event.getReceiverPhone(),
                String.format("₹%.2f received from %s. Your Paytm wallet is updated.",
                        event.getAmount(),
                        event.getSenderPhone()));
    }

    @KafkaListener(
        topics  = "paytm.transfer.failed",
        groupId = "notification-service"
    )
    public void onTransferFailed(TransferFailedEvent event) {
        log.warn("Transfer failed for user {}: {}", event.getSenderUserId(), event.getReason());
        // smsService.send(senderPhone, "Transfer of ₹" + event.getAmount() + " failed: " + event.getReason());
    }
}
