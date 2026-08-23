package com.example.disbursement.domain.exception;

public class ContractNotFoundException extends DisbursementDomainException {

    public ContractNotFoundException(String contractNo) {
        super("Loan contract not found: " + contractNo);
    }

    @Override
    public String code() {
        return "CONTRACT_NOT_FOUND";
    }

    @Override
    public String field() {
        return "contractNo";
    }
}
