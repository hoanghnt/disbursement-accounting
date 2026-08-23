package com.example.disbursement.domain.model;

import java.time.LocalDate;
import java.util.Objects;

/** A new disbursement request submitted by a maker. */
public record NewDisbursementCommand(
        String contractNo,
        Money amount,
        String customerAccountNo,
        LocalDate valueDate,
        String note,
        String createdBy) {

    public NewDisbursementCommand {
        Objects.requireNonNull(contractNo, "Contract number must not be null");
        Objects.requireNonNull(amount, "Amount must not be null");
        Objects.requireNonNull(customerAccountNo, "Receiving account must not be null");
        Objects.requireNonNull(valueDate, "Value date must not be null");
        Objects.requireNonNull(createdBy, "Creator must not be null");
    }
}
