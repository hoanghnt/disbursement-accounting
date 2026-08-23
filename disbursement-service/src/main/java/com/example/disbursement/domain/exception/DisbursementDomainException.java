package com.example.disbursement.domain.exception;

/** Base of every disbursement business error. Each subclass carries its own code (contract doc 03 §2.11). */
public abstract class DisbursementDomainException extends RuntimeException {

    protected DisbursementDomainException(String message) {
        super(message);
    }

    public abstract String code();

    /** Offending field name, null when the error is not tied to a specific field. */
    public String field() {
        return null;
    }
}
