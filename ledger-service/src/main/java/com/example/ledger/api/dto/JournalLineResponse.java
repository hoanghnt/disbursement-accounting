package com.example.ledger.api.dto;

import com.example.ledger.domain.model.EntrySide;

public record JournalLineResponse(
        int lineNo,
        EntrySide side,
        String accountNo,
        String accountName,
        String amount) {
}
