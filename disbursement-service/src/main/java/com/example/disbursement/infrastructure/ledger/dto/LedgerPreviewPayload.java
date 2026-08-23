package com.example.disbursement.infrastructure.ledger.dto;

import java.time.LocalDate;
import java.util.Map;

/** Like {@link LedgerPostingPayload} but without an idempotency key: a preview writes nothing. */
public record LedgerPreviewPayload(
        String transactionType,
        LocalDate valueDate,
        String currency,
        String amount,
        String customerAccountNo,
        Map<String, String> reference,
        String createdBy) {
}
