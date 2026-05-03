package com.paytm.ledger.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record JournalRequest(
    @NotBlank String reference,
    @NotBlank String description,
    @NotEmpty @Valid List<JournalLineRequest> lines
) {}
