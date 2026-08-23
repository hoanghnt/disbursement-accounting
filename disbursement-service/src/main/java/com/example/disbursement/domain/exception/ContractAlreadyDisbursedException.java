package com.example.disbursement.domain.exception;

public class ContractAlreadyDisbursedException extends DisbursementDomainException {

    public ContractAlreadyDisbursedException(String contractNo) {
        super("Loan contract " + contractNo + " has already been disbursed");
    }

    @Override
    public String code() {
        return "CONTRACT_ALREADY_DISBURSED";
    }
}
