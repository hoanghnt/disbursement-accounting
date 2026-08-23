package com.example.disbursement.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Reason for a rejection or a reversal.
 *
 * <p>Mandatory: refusing or cancelling a money transfer is an action that has to be justified, and
 * a blank reason makes the audit trail say nothing.
 */
public record ReasonRequest(@NotBlank(message = "Reason is required") String reason) {
}
