package com.paytm.fraud.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.paytm.fraud.dto.TransactionEvent;
import com.paytm.fraud.service.FraudDetectionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransactionCompletedConsumer {

    private final FraudDetectionService fraudService;
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @KafkaListener(topics = "transaction.completed", groupId = "fraud-service")
    public void onTransactionCompleted(String message) {
        try {
            TransactionEvent event = mapper.readValue(message, TransactionEvent.class);
            log.debug("Evaluating txn={} amount={}", event.getTransactionId(), event.getAmount());
            fraudService.evaluate(event);
        } catch (Exception e) {
            log.error("Failed to process transaction.completed: {}", message, e);
            // In production: dead-letter queue or retry topic
        }
    }
}
