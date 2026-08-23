package com.example.disbursement.infrastructure.ledger.dto;

import java.time.LocalDate;
import java.util.Map;

/** Request body of POST /api/v1/postings (contract doc 03 §1.1). */
public record LedgerPostingPayload(
        String idempotencyKey,
        String transactionType,
        LocalDate valueDate,
        String currency,
        String amount,
        String customerAccountNo,
        Map<String, String> reference,
        String createdBy) {
}
