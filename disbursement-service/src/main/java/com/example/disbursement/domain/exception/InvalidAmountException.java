package com.example.disbursement.domain.exception;

public class InvalidAmountException extends DisbursementDomainException {

    public InvalidAmountException(String message) {
        super(message);
    }

    @Override
    public String code() {
        return "INVALID_AMOUNT";
    }

    @Override
    public String field() {
        return "amount";
    }
}
