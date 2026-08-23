package com.example.ledger.domain.model;

import java.util.Objects;

/** One debit or credit line of a journal entry. */
public record JournalLine(int lineNo, EntrySide side, String accountNo, Money amount) {

    public JournalLine {
        if (lineNo <= 0) {
            throw new IllegalArgumentException("Line number must be greater than 0, got " + lineNo);
        }
        Objects.requireNonNull(side, "Entry side must not be null");
        Objects.requireNonNull(accountNo, "Account number must not be null");
        Objects.requireNonNull(amount, "Line amount must not be null");
    }

    /** The opposite side, same account and amount — used when building a reversal entry. */
    public JournalLine flip() {
        return new JournalLine(lineNo, side.opposite(), accountNo, amount);
    }

    public boolean isDebit() {
        return side == EntrySide.DEBIT;
    }
}
