package com.example.disbursement.application;

import com.example.disbursement.domain.model.DisbursementRequest;

/**
 * One request together with its preview entry.
 *
 * @param preview null once the request leaves {@code PENDING}, or when the ledger did not answer
 */
public record DisbursementDetail(DisbursementRequest request, LedgerEntry preview) {
}
