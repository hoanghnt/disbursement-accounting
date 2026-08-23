package com.example.ledger.domain.model;

/** Side of a journal line. Debit is the left column, credit the right — neither implies owing money. */
public enum EntrySide {
    DEBIT,
    CREDIT;

    public EntrySide opposite() {
        return this == DEBIT ? CREDIT : DEBIT;
    }
}
