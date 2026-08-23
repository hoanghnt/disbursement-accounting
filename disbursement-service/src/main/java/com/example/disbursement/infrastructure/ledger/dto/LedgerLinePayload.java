package com.example.disbursement.infrastructure.ledger.dto;

public record LedgerLinePayload(
        int lineNo,
        String side,
        String accountNo,
        String accountName,
        String amount) {
}
