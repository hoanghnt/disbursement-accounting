package com.example.ledger.api.error;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Shared error shape for both services (contract doc 03 §0.4).
 *
 * @param field present only when the error belongs to a specific field, which is why this record
 *              drops nulls instead of following the application-wide Jackson setting
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String code, String message, String field, String traceId) {

    public static ErrorResponse of(String code, String message, String field, String traceId) {
        return new ErrorResponse(code, message, field, traceId);
    }
}
