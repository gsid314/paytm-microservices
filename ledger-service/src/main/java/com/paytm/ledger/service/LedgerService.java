package com.paytm.ledger.service;

import com.paytm.ledger.domain.*;
import com.paytm.ledger.dto.*;
import com.paytm.ledger.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class LedgerService {

    private final JournalEntryRepository journalRepo;
    private final JournalLineRepository  lineRepo;
    private final ChartOfAccountRepository accountRepo;
    private final KafkaTemplate<String, String> kafka;

    // ────────────────────────────────────────────────────────────────
    //  POST a journal entry (idempotent via reference)
    // ────────────────────────────────────────────────────────────────
    @Transactional
    public JournalEntry postJournal(JournalRequest req) {
        // Idempotency guard
        if (journalRepo.existsByReference(req.reference())) {
            log.info("Journal already posted for reference={}, skipping", req.reference());
            return journalRepo.findByReference(req.reference()).orElseThrow();
        }

        // Validate double-entry balance: ΣDebit == ΣCredit
        BigDecimal totalDebit  = req.lines().stream().map(JournalLineRequest::debitAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCredit = req.lines().stream().map(JournalLineRequest::creditAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalDebit.compareTo(totalCredit) != 0) {
            throw new IllegalArgumentException(
                "Journal is not balanced: totalDebit=" + totalDebit + " totalCredit=" + totalCredit);
        }

        // Build header
        JournalEntry entry = new JournalEntry();
        entry.setReference(req.reference());
        entry.setDescription(req.description());
        entry.setStatus(JournalStatus.POSTED);

        // Build lines
        for (JournalLineRequest lr : req.lines()) {
            ChartOfAccount acct = accountRepo.findById(lr.accountCode())
                .orElseThrow(() -> new IllegalArgumentException("Unknown account code: " + lr.accountCode()));

            JournalLine line = new JournalLine();
            line.setJournalEntry(entry);
            line.setAccount(acct);
            line.setDebitAmount(lr.debitAmount());
            line.setCreditAmount(lr.creditAmount());
            line.setMemo(lr.memo());
            entry.getLines().add(line);
        }

        JournalEntry saved = journalRepo.save(entry);
        log.info("Journal posted: id={} reference={} lines={}", saved.getId(), saved.getReference(), saved.getLines().size());

        // Emit event for downstream consumers (audit trail, reporting)
        kafka.send("ledger.posted", saved.getReference(),
            "{\"journalId\":" + saved.getId() + ",\"reference\":\"" + saved.getReference() + "\"}");

        return saved;
    }

    // ────────────────────────────────────────────────────────────────
    //  VOID a journal entry (reverse all lines)
    // ────────────────────────────────────────────────────────────────
    @Transactional
    public JournalEntry voidJournal(String reference) {
        JournalEntry entry = journalRepo.findByReference(reference)
            .orElseThrow(() -> new IllegalArgumentException("Journal not found: " + reference));

        if (entry.getStatus() == JournalStatus.VOIDED) {
            return entry;
        }

        // Post a reversing entry
        JournalRequest reversal = new JournalRequest(
            "VOID-" + reference,
            "Reversal of: " + entry.getDescription(),
            entry.getLines().stream().map(l -> new JournalLineRequest(
                l.getAccount().getAccountCode(),
                l.getCreditAmount(),   // swap debit ↔ credit
                l.getDebitAmount(),
                "REVERSAL: " + l.getMemo()
            )).toList()
        );
        postJournal(reversal);

        // Mark original as VOIDED
        entry.setStatus(JournalStatus.VOIDED);
        return journalRepo.save(entry);
    }

    // ────────────────────────────────────────────────────────────────
    //  ACCOUNT BALANCE
    // ────────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public AccountBalanceResponse getBalance(String accountCode) {
        ChartOfAccount acct = accountRepo.findById(accountCode)
            .orElseThrow(() -> new IllegalArgumentException("Unknown account: " + accountCode));

        BigDecimal net = lineRepo.netBalance(accountCode);
        if (net == null) net = BigDecimal.ZERO;

        // For CREDIT-normal accounts, invert sign so balance reads positive
        BigDecimal balance = acct.getNormalBalance() == NormalBalance.DEBIT
            ? net
            : net.negate();

        return new AccountBalanceResponse(
            acct.getAccountCode(),
            acct.getAccountName(),
            acct.getAccountType().name(),
            acct.getNormalBalance().name(),
            net,
            balance
        );
    }

    // ────────────────────────────────────────────────────────────────
    //  ACCOUNT STATEMENT (all lines for an account)
    // ────────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<StatementLineResponse> getStatement(String accountCode) {
        return lineRepo.findByAccount_AccountCodeOrderByCreatedAtDesc(accountCode)
            .stream()
            .map(l -> new StatementLineResponse(
                l.getId(),
                l.getJournalEntry().getId(),
                l.getJournalEntry().getReference(),
                l.getJournalEntry().getDescription(),
                l.getMemo(),
                l.getDebitAmount(),
                l.getCreditAmount(),
                l.getCreatedAt()
            )).toList();
    }

    // ────────────────────────────────────────────────────────────────
    //  LIST ACCOUNTS
    // ────────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<ChartOfAccount> listAccounts() {
        return accountRepo.findAll();
    }

    // ────────────────────────────────────────────────────────────────
    //  LIST JOURNALS
    // ────────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<JournalEntry> listJournals() {
        return journalRepo.findAll();
    }
}
