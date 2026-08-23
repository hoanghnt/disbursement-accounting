package com.example.ledger.domain.exception;

/** Posting amount is invalid: not positive, malformed, or in an unsupported currency. */
public class InvalidAmountException extends LedgerDomainException {

    private final String field;

    public InvalidAmountException(String message) {
        this(message, "amount");
    }

    public InvalidAmountException(String message, String field) {
        super(message);
        this.field = field;
    }

    /** Offending field name, so the api layer can fill {@code field} in the error response. */
    public String field() {
        return field;
    }

    @Override
    public String code() {
        return "INVALID_AMOUNT";
    }
}
