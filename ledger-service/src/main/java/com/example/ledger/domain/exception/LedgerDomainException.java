package com.example.ledger.domain.exception;

/** Base of every ledger business error. Each subclass carries its own code (contract doc 03 §1.11). */
public abstract class LedgerDomainException extends RuntimeException {

    protected LedgerDomainException(String message) {
        super(message);
    }

    /** Error code returned to the client, e.g. {@code UNBALANCED_ENTRY}. */
    public abstract String code();
}
