package com.paytm.ledger.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record JournalLineRequest(
    @NotBlank String accountCode,
    @NotNull BigDecimal debitAmount,
    @NotNull BigDecimal creditAmount,
    String memo
) {}
