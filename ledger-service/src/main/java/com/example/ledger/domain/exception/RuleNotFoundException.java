package com.example.ledger.domain.exception;

import com.example.ledger.domain.model.TransactionType;

/** No accounting rule rows are configured for the requested transaction type. */
public class RuleNotFoundException extends LedgerDomainException {

    private final TransactionType transactionType;

    public RuleNotFoundException(TransactionType transactionType) {
        super("No accounting rule configured for transaction type " + transactionType);
        this.transactionType = transactionType;
    }

    public TransactionType transactionType() {
        return transactionType;
    }

    @Override
    public String code() {
        return "RULE_NOT_FOUND";
    }
}
