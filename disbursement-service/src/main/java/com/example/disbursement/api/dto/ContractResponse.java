package com.example.disbursement.api.dto;

import com.example.disbursement.domain.model.ContractStatus;

public record ContractResponse(
        String contractNo,
        String customerName,
        String customerAccountNo,
        String limitAmount,
        ContractStatus status,
        boolean disbursed) {
}
