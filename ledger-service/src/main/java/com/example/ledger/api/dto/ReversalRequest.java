package com.example.ledger.api.dto;

import jakarta.validation.constraints.NotBlank;

public record ReversalRequest(
        @NotBlank(message = "Idempotency key is required") String idempotencyKey,
        String reason,
        @NotBlank(message = "Acting user is required") String createdBy) {
}
