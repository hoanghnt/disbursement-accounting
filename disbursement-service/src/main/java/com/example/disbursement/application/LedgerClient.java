package com.example.disbursement.application;

import com.example.disbursement.domain.model.DisbursementRequest;
import java.util.Optional;

/**
 * Outbound port to ledger-service.
 *
 * <p>Declared in the application layer because it states what the use cases need; that it happens to
 * speak REST is an infrastructure concern.
 *
 * <p>Every method throws {@link LedgerBusinessException} when the ledger refuses with a reason, and
 * {@link LedgerUnavailableException} when there is no certain answer.
 */
public interface LedgerClient {

    /** Posts the entry. The idempotency key is the request id, so retrying is always safe. */
    LedgerEntry post(DisbursementRequest request, String createdBy);

    /** Appends a reversal for the entry already posted for this request. */
    LedgerEntry reverse(DisbursementRequest request, String reason, String createdBy);

    /**
     * Builds a preview entry.
     *
     * <p>Returns empty when the ledger does not answer: the detail screen still renders, only
     * without the preview. That is why this method returns {@link Optional} instead of throwing
     * like the two above.
     */
    Optional<LedgerEntry> preview(DisbursementRequest request);
}
