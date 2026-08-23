package com.example.ledger.domain.exception;

public class AccountInactiveException extends LedgerDomainException {

    private final String accountNo;

    public AccountInactiveException(String accountNo) {
        super("Account " + accountNo + " is closed and cannot be posted to");
        this.accountNo = accountNo;
    }

    public String accountNo() {
        return accountNo;
    }

    @Override
    public String code() {
        return "ACCOUNT_INACTIVE";
    }
}
