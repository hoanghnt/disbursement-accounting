package com.example.ledger.domain.model;

import java.util.Objects;

/**
 * One row of the accounting rule table (contract doc 03 §1.10).
 *
 * <p>Rules are <b>data</b>, not code: adding a transaction type means adding rows here.
 * {@code JournalBuilder} contains no branch on transaction type at all.
 */
public record AccountingRule(
        TransactionType transactionType,
        int lineNo,
        EntrySide side,
        AccountSource accountSource,
        String accountRef,
        AmountSource amountSource) {

    public AccountingRule {
        Objects.requireNonNull(transactionType, "Transaction type must not be null");
        if (lineNo <= 0) {
            throw new IllegalArgumentException("Line number must be greater than 0, got " + lineNo);
        }
        Objects.requireNonNull(side, "Entry side must not be null");
        Objects.requireNonNull(accountSource, "Account source must not be null");
        Objects.requireNonNull(accountRef, "Account reference must not be null");
        Objects.requireNonNull(amountSource, "Amount source must not be null");
    }
}
