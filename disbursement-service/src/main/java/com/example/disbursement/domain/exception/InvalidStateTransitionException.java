package com.example.disbursement.domain.exception;

import com.example.disbursement.domain.model.DisbursementStatus;

public class InvalidStateTransitionException extends DisbursementDomainException {

    public InvalidStateTransitionException(DisbursementStatus from, DisbursementStatus to) {
        super("Request is %s and cannot move to %s".formatted(from, to));
    }

    @Override
    public String code() {
        return "INVALID_STATE_TRANSITION";
    }
}
