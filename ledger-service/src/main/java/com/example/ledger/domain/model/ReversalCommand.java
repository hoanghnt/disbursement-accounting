package com.example.ledger.domain.model;

import java.util.Objects;

/**
 * A request to reverse a posted entry.
 *
 * @param idempotencyKey duplicate-guard key, built by disbursement as "REV-" + disbursement id.
 *                       It must be derivable from the id: a random key would let a retry after a
 *                       timeout create a second reversal entry
 */
public record ReversalCommand(String idempotencyKey, String reason, String createdBy) {

    public ReversalCommand {
        Objects.requireNonNull(idempotencyKey, "Idempotency key must not be null");
        Objects.requireNonNull(createdBy, "Acting user must not be null");
    }
}
