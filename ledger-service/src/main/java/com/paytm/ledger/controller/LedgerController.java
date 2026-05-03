package com.paytm.ledger.controller;

import com.paytm.ledger.domain.ChartOfAccount;
import com.paytm.ledger.domain.JournalEntry;
import com.paytm.ledger.dto.*;
import com.paytm.ledger.service.LedgerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ledger")
@RequiredArgsConstructor
public class LedgerController {

    private final LedgerService ledgerService;

    // ── Health ──────────────────────────────────────────────────────
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "ledger-service");
    }

    // ── Chart of Accounts ───────────────────────────────────────────
    @GetMapping("/accounts")
    public List<ChartOfAccount> listAccounts() {
        return ledgerService.listAccounts();
    }

    @GetMapping("/accounts/{code}/balance")
    public AccountBalanceResponse getBalance(@PathVariable String code) {
        return ledgerService.getBalance(code);
    }

    @GetMapping("/accounts/{code}/statement")
    public List<StatementLineResponse> getStatement(@PathVariable String code) {
        return ledgerService.getStatement(code);
    }

    // ── Journals ────────────────────────────────────────────────────
    @GetMapping("/journals")
    public List<JournalEntry> listJournals() {
        return ledgerService.listJournals();
    }

    @PostMapping("/journals")
    public ResponseEntity<JournalEntry> postJournal(@Valid @RequestBody JournalRequest req) {
        JournalEntry entry = ledgerService.postJournal(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(entry);
    }

    @PostMapping("/journals/{reference}/void")
    public JournalEntry voidJournal(@PathVariable String reference) {
        return ledgerService.voidJournal(reference);
    }
}
