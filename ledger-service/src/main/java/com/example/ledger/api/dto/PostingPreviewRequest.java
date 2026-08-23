package com.example.ledger.api.dto;

import com.example.ledger.domain.model.TransactionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.Map;

/**
 * Like {@link PostingRequest} but without an idempotency key: a preview writes nothing, so there is
 * nothing to guard against. Kept as a separate record so the constraint lives in the type rather
 * than in a check scattered through the controller.
 */
public record PostingPreviewRequest(
        @NotNull(message = "Transaction type is required") TransactionType transactionType,
        @NotNull(message = "Value date is required") LocalDate valueDate,
        @NotBlank(message = "Currency is required") String currency,
        @NotBlank(message = "Amount is required") String amount,
        @NotBlank(message = "Receiving account number is required") String customerAccountNo,
        Map<String, String> reference,
        @NotBlank(message = "Acting user is required") String createdBy) {
}
