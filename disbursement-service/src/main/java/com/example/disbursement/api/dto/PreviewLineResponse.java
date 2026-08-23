package com.example.disbursement.api.dto;

public record PreviewLineResponse(
        int lineNo,
        String side,
        String accountNo,
        String accountName,
        String amount) {
}
