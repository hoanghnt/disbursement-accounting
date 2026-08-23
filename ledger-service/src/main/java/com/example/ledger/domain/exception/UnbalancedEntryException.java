package com.example.ledger.domain.exception;

/** Entry breaks double-entry rules: too few lines, a non-positive line, or unequal sides. */
public class UnbalancedEntryException extends LedgerDomainException {

    public UnbalancedEntryException(String message) {
        super(message);
    }

    @Override
    public String code() {
        return "UNBALANCED_ENTRY";
    }
}
