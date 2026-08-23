package com.example.ledger.domain.model;

import java.util.Objects;

public record Account(
        String accountNo,
        String accountName,
        AccountType accountType,
        NormalBalance normalBalance,
        AccountStatus status,
        String currency) {

    public Account {
        Objects.requireNonNull(accountNo, "Account number must not be null");
        Objects.requireNonNull(accountName, "Account name must not be null");
        Objects.requireNonNull(accountType, "Account type must not be null");
        Objects.requireNonNull(normalBalance, "Normal balance must not be null");
        Objects.requireNonNull(status, "Account status must not be null");
        Objects.requireNonNull(currency, "Currency must not be null");
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }
}
