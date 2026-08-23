package com.example.disbursement.domain.exception;

/**
 * No such disbursement request.
 *
 * <p>{@code DISBURSEMENT_NOT_FOUND} is missing from the error table in contract doc 03 §2.11, yet
 * every endpoint taking a {@code {disbursementId}} needs it. Reported as a gap rather than silently
 * amending a frozen contract.
 */
public class DisbursementNotFoundException extends DisbursementDomainException {

    public DisbursementNotFoundException(String disbursementId) {
        super("Disbursement request not found: " + disbursementId);
    }

    @Override
    public String code() {
        return "DISBURSEMENT_NOT_FOUND";
    }
}
