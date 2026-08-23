package com.example.disbursement.domain.exception;

import com.example.disbursement.domain.model.Money;

public class AmountExceedsLimitException extends DisbursementDomainException {

    public AmountExceedsLimitException(Money amount, Money limitAmount) {
        super("Disbursement amount %s exceeds the contract limit %s".formatted(amount, limitAmount));
    }

    @Override
    public String code() {
        return "AMOUNT_EXCEEDS_LIMIT";
    }

    @Override
    public String field() {
        return "amount";
    }
}
