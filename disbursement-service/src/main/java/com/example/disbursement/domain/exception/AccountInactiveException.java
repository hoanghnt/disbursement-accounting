package com.example.disbursement.domain.exception;

public class AccountInactiveException extends DisbursementDomainException {

    public AccountInactiveException(String accountNo) {
        super("Receiving account " + accountNo + " is closed");
    }

    @Override
    public String code() {
        return "ACCOUNT_INACTIVE";
    }

    @Override
    public String field() {
        return "customerAccountNo";
    }
}
