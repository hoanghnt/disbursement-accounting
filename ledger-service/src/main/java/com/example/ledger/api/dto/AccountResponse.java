package com.example.ledger.api.dto;

import com.example.ledger.domain.model.AccountStatus;
import com.example.ledger.domain.model.AccountType;
import com.example.ledger.domain.model.NormalBalance;

public record AccountResponse(
        String accountNo,
        String accountName,
        AccountType accountType,
        NormalBalance normalBalance,
        AccountStatus status,
        String currency,
        String totalDebit,
        String totalCredit,
        String balance) {
}
