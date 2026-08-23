package com.example.disbursement.application;

/**
 * The ledger refused for a business reason — any 4xx response.
 *
 * <p>The split from {@link LedgerUnavailableException} is the most important distinction in the
 * system: here we <b>know</b> the ledger wrote nothing, so marking the request failed is correct.
 */
public class LedgerBusinessException extends RuntimeException {

    private final String code;

    public LedgerBusinessException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
