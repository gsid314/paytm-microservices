package com.paytm.ledger.dto;

import java.math.BigDecimal;

public record AccountBalanceResponse(
    String accountCode,
    String accountName,
    String accountType,
    String normalBalance,
    BigDecimal netBalance,   // positive = debit side, negative = credit side
    BigDecimal balance       // always positive, semantically correct for the account type
) {}
