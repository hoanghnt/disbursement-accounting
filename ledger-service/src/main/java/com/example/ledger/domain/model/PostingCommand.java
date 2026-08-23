package com.example.ledger.domain.model;

import com.example.ledger.domain.exception.UnknownAccountRefException;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;

/**
 * A business event sent to the ledger. The ledger accepts events, never ready-made entries —
 * choosing the account pair belongs to the rule table, not to the caller.
 *
 * @param idempotencyKey duplicate-guard key; null for a preview, which writes nothing
 */
public record PostingCommand(
        String idempotencyKey,
        TransactionType transactionType,
        LocalDate valueDate,
        LocalDate bookingDate,
        Money amount,
        String customerAccountNo,
        Map<String, String> reference,
        String createdBy) {

    public PostingCommand {
        Objects.requireNonNull(transactionType, "Transaction type must not be null");
        Objects.requireNonNull(valueDate, "Value date must not be null");
        Objects.requireNonNull(bookingDate, "Booking date must not be null");
        Objects.requireNonNull(amount, "Amount must not be null");
        Objects.requireNonNull(createdBy, "Acting user must not be null");
        reference = reference == null ? Map.of() : Map.copyOf(reference);
    }

    /**
     * Resolves a field referenced by a rule through {@link AccountSource#FROM_REQUEST}.
     *
     * <p>This switches on a <b>field name</b>, not on a transaction type, so it does not break the
     * rules-as-data principle: adding a transaction type is still only adding rule rows.
     */
    public String resolve(String accountRef) {
        return switch (accountRef) {
            case "customerAccountNo" -> customerAccountNo;
            default -> throw new UnknownAccountRefException(accountRef);
        };
    }
}
