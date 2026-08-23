package com.example.disbursement.infrastructure.ledger.dto;

/** Response of GET /api/v1/accounts/{accountNo}, keeping only what BR-06 needs. */
public record LedgerAccountPayload(String accountNo, String status) {

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }
}
