package com.example.ledger.domain.exception;

public class AccountNotFoundException extends LedgerDomainException {

    private final String accountNo;

    public AccountNotFoundException(String accountNo) {
        super("Account not found: " + accountNo);
        this.accountNo = accountNo;
    }

    public String accountNo() {
        return accountNo;
    }

    @Override
    public String code() {
        return "ACCOUNT_NOT_FOUND";
    }
}
