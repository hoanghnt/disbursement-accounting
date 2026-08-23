package com.example.disbursement.domain.exception;

import com.example.disbursement.domain.model.ContractStatus;

public class ContractNotApprovedException extends DisbursementDomainException {

    public ContractNotApprovedException(String contractNo, ContractStatus status) {
        super("Loan contract %s is %s; only an approved contract may be disbursed"
                .formatted(contractNo, status));
    }

    @Override
    public String code() {
        return "CONTRACT_NOT_APPROVED";
    }
}
