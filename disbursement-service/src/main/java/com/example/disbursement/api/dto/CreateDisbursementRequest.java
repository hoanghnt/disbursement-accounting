package com.example.disbursement.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/** Contract doc 03 §2.3. Amount is a string, not a number — see §0.1 for why. */
public record CreateDisbursementRequest(
        @NotBlank(message = "Contract number is required") String contractNo,
        @NotBlank(message = "Amount is required") String amount,
        @NotBlank(message = "Receiving account is required") String customerAccountNo,
        @NotNull(message = "Value date is required") LocalDate valueDate,
        String note) {
}
