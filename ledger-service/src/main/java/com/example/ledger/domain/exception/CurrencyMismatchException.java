package com.example.ledger.domain.exception;

/**
 * Arithmetic between two different currencies.
 *
 * <p>A precondition violation of {@code Money}, not a business error, so it carries no API error
 * code: it cannot be reached from outside while the system is VND-only.
 */
public class CurrencyMismatchException extends IllegalArgumentException {

    public CurrencyMismatchException(String left, String right) {
        super("Cannot compute between " + left + " and " + right);
    }
}
