package com.example.disbursement.domain.service;

/**
 * Generates disbursement request ids. The id doubles as the ledger idempotency key, so it must be
 * unique and stable for the whole lifetime of the request.
 */
public interface DisbursementIdGenerator {

    /** Next id, formatted {@code DR-yyyy-nnnn}. */
    String next();
}
