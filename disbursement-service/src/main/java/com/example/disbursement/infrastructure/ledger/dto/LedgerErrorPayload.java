package com.example.disbursement.infrastructure.ledger.dto;

/** The ledger's shared error body (contract doc 03 §0.4). */
public record LedgerErrorPayload(String code, String message, String field, String traceId) {
}
