package com.example.disbursement.api.error;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Shared error shape for both services (contract doc 03 §0.4).
 *
 * @param field present only when the error belongs to a specific field
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String code, String message, String field, String traceId) {

    public static ErrorResponse of(String code, String message, String field, String traceId) {
        return new ErrorResponse(code, message, field, traceId);
    }
}
