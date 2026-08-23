package com.example.disbursement.application;

public record LedgerLine(
        int lineNo,
        String side,
        String accountNo,
        String accountName,
        String amount) {
}
