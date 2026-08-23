package com.example.disbursement.domain.exception;

/**
 * Comparing two amounts in different currencies — a {@code Money} precondition violation, not a
 * business error, so it carries no API error code.
 */
public class CurrencyMismatchException extends IllegalArgumentException {

    public CurrencyMismatchException(String left, String right) {
        super("Cannot compute between " + left + " and " + right);
    }
}
