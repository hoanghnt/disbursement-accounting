package com.example.ledger.api.dto;

import com.example.ledger.domain.model.TransactionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.Map;

/**
 * A posting command sent to the ledger.
 *
 * <p>Amount is a <b>string</b>, not a number (contract doc 03 §0.1): JavaScript uses float64 for
 * every number, so sending money as a JSON number invites precision loss exactly where none is allowed.
 */
public record PostingRequest(
        @NotBlank(message = "Idempotency key is required") String idempotencyKey,
        @NotNull(message = "Transaction type is required") TransactionType transactionType,
        @NotNull(message = "Value date is required") LocalDate valueDate,
        @NotBlank(message = "Currency is required") String currency,
        @NotBlank(message = "Amount is required") String amount,
        @NotBlank(message = "Receiving account number is required") String customerAccountNo,
        Map<String, String> reference,
        @NotBlank(message = "Acting user is required") String createdBy) {
}
