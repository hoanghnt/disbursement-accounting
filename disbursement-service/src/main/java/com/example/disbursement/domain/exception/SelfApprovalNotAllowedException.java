package com.example.disbursement.domain.exception;

/**
 * The creator tried to approve their own request (BR-07).
 *
 * <p>This is the bank's four-eyes principle, not a bookkeeping note: storing maker and checker in
 * two columns while still allowing self-approval is not maker-checker.
 */
public class SelfApprovalNotAllowedException extends DisbursementDomainException {

    public SelfApprovalNotAllowedException(String disbursementId, String userId) {
        super("User %s created request %s and may not approve it"
                .formatted(userId, disbursementId));
    }

    @Override
    public String code() {
        return "SELF_APPROVAL_NOT_ALLOWED";
    }
}
