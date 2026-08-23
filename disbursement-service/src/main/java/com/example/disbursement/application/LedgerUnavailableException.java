package com.example.disbursement.application;

/**
 * No certain answer from the ledger — 5xx, timeout, or no connection.
 *
 * <p>Here we do <b>not</b> know whether the ledger posted. That is why the request stays
 * {@code POSTING} instead of being marked {@code FAILED}: reporting failure for money that may
 * already be on the books is a far more expensive mistake than leaving a request awaiting retry.
 */
public class LedgerUnavailableException extends RuntimeException {

    public LedgerUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
