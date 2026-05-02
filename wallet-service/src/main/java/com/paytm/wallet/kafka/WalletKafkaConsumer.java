package com.paytm.wallet.kafka;

import com.paytm.common.events.TransferRequestedEvent;
import com.paytm.common.events.UserRegisteredEvent;
import com.paytm.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component @RequiredArgsConstructor @Slf4j
public class WalletKafkaConsumer {

    private final WalletService walletService;

    /**
     * Consumes paytm.user.registered → creates wallet for new user.
     * concurrency=3: 3 threads consuming in parallel.
     */
    @KafkaListener(
        topics      = "paytm.user.registered",
        groupId     = "wallet-service",
        concurrency = "3"
    )
    public void onUserRegistered(UserRegisteredEvent event) {
        log.info("Creating wallet for new user {}", event.getUserId());
        walletService.createWallet(event);
    }

    /**
     * Consumes paytm.transfer.requested → processes actual debit/credit.
     * concurrency=10: 10 threads processing transfers in parallel.
     * This is the main throughput knob — increase for higher load.
     */
    @KafkaListener(
        topics      = "paytm.transfer.requested",
        groupId     = "wallet-service",
        concurrency = "10"
    )
    public void onTransferRequested(
            TransferRequestedEvent event,
            @Header(KafkaHeaders.RECEIVED_KEY) String key) {
        try {
            walletService.processTransfer(event);
        } catch (Exception e) {
            walletService.handleTransferFailure(event, e);
        }
    }
}
