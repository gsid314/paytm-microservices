package com.paytm.ledger.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paytm.ledger.dto.JournalLineRequest;
import com.paytm.ledger.dto.JournalRequest;
import com.paytm.ledger.service.LedgerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Listens to events from other services and auto-posts double-entry ledger entries.
 *
 * Accounting rules used:
 *
 *  WALLET TOPUP (wallet.credited)
 *    DR 1001  Cash / Float Account       amount
 *    CR 2001  User Wallet Payable        amount
 *
 *  P2P TRANSFER (transaction.completed)
 *    DR 2001  User Wallet Payable        amount   (sender's obligation decreases)
 *    CR 2001  User Wallet Payable        amount   (receiver's obligation increases)
 *    (Net effect on 2001 = 0; the float stays the same — only internal reallocation)
 *    DR 2001  User Wallet Payable        fee      (fee deducted from sender)
 *    CR 4001  Transaction Fee Revenue   fee
 *
 *  FRAUD WRITE-OFF (transaction.fraud_confirmed)
 *    DR 5002  Fraud Loss Expense         amount
 *    CR 1001  Cash / Float Account       amount
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TransactionEventConsumer {

    private static final String CASH_ACCOUNT   = "1001";
    private static final String WALLET_PAYABLE = "2001";
    private static final String FEE_REVENUE    = "4001";
    private static final String FRAUD_EXPENSE  = "5002";

    private static final BigDecimal TRANSFER_FEE_RATE = new BigDecimal("0.005"); // 0.5%

    private final LedgerService ledgerService;
    private final ObjectMapper  mapper = new ObjectMapper();

    // ──────────────────────────────────────────────────────────
    //  Wallet topped up
    // ──────────────────────────────────────────────────────────
    @KafkaListener(topics = "wallet.credited", groupId = "ledger-service")
    public void onWalletCredited(String message) {
        try {
            JsonNode node   = mapper.readTree(message);
            String   ref    = "TOPUP-" + node.get("transactionId").asText();
            BigDecimal amt  = new BigDecimal(node.get("amount").asText());
            String   userId = node.has("userId") ? node.get("userId").asText() : "unknown";

            JournalRequest req = new JournalRequest(
                ref,
                "Wallet topup for user " + userId,
                List.of(
                    new JournalLineRequest(CASH_ACCOUNT,   amt,          BigDecimal.ZERO, "Cash received"),
                    new JournalLineRequest(WALLET_PAYABLE, BigDecimal.ZERO, amt,           "Liability to user " + userId)
                )
            );
            ledgerService.postJournal(req);
        } catch (Exception e) {
            log.error("Failed to process wallet.credited: {}", message, e);
        }
    }

    // ──────────────────────────────────────────────────────────
    //  P2P transfer completed
    // ──────────────────────────────────────────────────────────
    @KafkaListener(topics = "transaction.completed", groupId = "ledger-service")
    public void onTransactionCompleted(String message) {
        try {
            JsonNode   node     = mapper.readTree(message);
            String     ref      = "TXN-" + node.get("transactionId").asText();
            BigDecimal amount   = new BigDecimal(node.get("amount").asText());
            String     sender   = node.has("senderId")   ? node.get("senderId").asText()   : "sender";
            String     receiver = node.has("receiverId") ? node.get("receiverId").asText() : "receiver";

            BigDecimal fee = amount.multiply(TRANSFER_FEE_RATE).setScale(4, java.math.RoundingMode.HALF_UP);
            BigDecimal netAmount = amount.subtract(fee);

            /*
             * Entry 1 — internal reallocation of wallet payable (net = 0 on 2001)
             * Entry 2 — fee recognition
             * Combined into one balanced journal:
             *
             *   DR 2001  amount         (sender owes less)
             *   CR 2001  netAmount      (receiver owed more)
             *   CR 4001  fee            (platform earns fee)
             */
            JournalRequest req = new JournalRequest(
                ref,
                "P2P transfer from " + sender + " to " + receiver,
                List.of(
                    new JournalLineRequest(WALLET_PAYABLE, amount,          BigDecimal.ZERO, "Debit sender " + sender),
                    new JournalLineRequest(WALLET_PAYABLE, BigDecimal.ZERO, netAmount,       "Credit receiver " + receiver),
                    new JournalLineRequest(FEE_REVENUE,    BigDecimal.ZERO, fee,             "Transfer fee 0.5%")
                )
            );
            ledgerService.postJournal(req);
        } catch (Exception e) {
            log.error("Failed to process transaction.completed: {}", message, e);
        }
    }

    // ──────────────────────────────────────────────────────────
    //  Fraud confirmed — write off the lost funds
    // ──────────────────────────────────────────────────────────
    @KafkaListener(topics = "transaction.fraud_confirmed", groupId = "ledger-service")
    public void onFraudConfirmed(String message) {
        try {
            JsonNode   node = mapper.readTree(message);
            String     ref  = "FRAUD-" + node.get("transactionId").asText();
            BigDecimal amt  = new BigDecimal(node.get("amount").asText());

            JournalRequest req = new JournalRequest(
                ref,
                "Fraud write-off for transaction " + node.get("transactionId").asText(),
                List.of(
                    new JournalLineRequest(FRAUD_EXPENSE, amt,          BigDecimal.ZERO, "Fraud loss"),
                    new JournalLineRequest(CASH_ACCOUNT,  BigDecimal.ZERO, amt,           "Float reduced")
                )
            );
            ledgerService.postJournal(req);
        } catch (Exception e) {
            log.error("Failed to process transaction.fraud_confirmed: {}", message, e);
        }
    }
}
