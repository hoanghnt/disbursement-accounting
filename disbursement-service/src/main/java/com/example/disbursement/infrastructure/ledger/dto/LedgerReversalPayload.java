package com.example.disbursement.infrastructure.ledger.dto;

public record LedgerReversalPayload(String idempotencyKey, String reason, String createdBy) {
}
