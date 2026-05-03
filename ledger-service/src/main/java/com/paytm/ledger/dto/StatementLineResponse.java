package com.paytm.ledger.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record StatementLineResponse(
    Long lineId,
    Long journalEntryId,
    String reference,
    String description,
    String memo,
    BigDecimal debitAmount,
    BigDecimal creditAmount,
    LocalDateTime createdAt
) {}
