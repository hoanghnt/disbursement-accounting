package com.example.disbursement.domain.exception;

public class AccountNotFoundException extends DisbursementDomainException {

    public AccountNotFoundException(String accountNo) {
        super("Receiving account not found: " + accountNo);
    }

    @Override
    public String code() {
        return "ACCOUNT_NOT_FOUND";
    }

    @Override
    public String field() {
        return "customerAccountNo";
    }
}
