package com.example.ledger.api.error;

import com.example.ledger.domain.exception.InvalidAmountException;
import com.example.ledger.domain.exception.LedgerDomainException;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Maps errors to the shared error shape in contract doc 03 §0.4.
 *
 * <p>Every business error carries its own code, so this needs one lookup table instead of a
 * {@code catch} branch per error type. A new error is a new row, not a new method.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Error code table from contract doc 03 §1.11. */
    private static final Map<String, HttpStatus> STATUS_BY_CODE = Map.of(
            "INVALID_AMOUNT", HttpStatus.BAD_REQUEST,
            "UNBALANCED_ENTRY", HttpStatus.BAD_REQUEST,
            "ACCOUNT_NOT_FOUND", HttpStatus.NOT_FOUND,
            "ACCOUNT_INACTIVE", HttpStatus.CONFLICT,
            "RULE_NOT_FOUND", HttpStatus.NOT_FOUND,
            "ENTRY_NOT_FOUND", HttpStatus.NOT_FOUND,
            "ENTRY_ALREADY_REVERSED", HttpStatus.CONFLICT);

    @ExceptionHandler(LedgerDomainException.class)
    public ResponseEntity<ErrorResponse> handleDomain(LedgerDomainException exception) {
        HttpStatus status = STATUS_BY_CODE.getOrDefault(exception.code(), HttpStatus.BAD_REQUEST);
        String field = exception instanceof InvalidAmountException invalidAmount
                ? invalidAmount.field()
                : null;

        String traceId = newTraceId();
        log.warn("[{}] {} — {}", traceId, exception.code(), exception.getMessage());

        return ResponseEntity.status(status)
                .body(ErrorResponse.of(exception.code(), exception.getMessage(), field, traceId));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
        FieldError firstError = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .orElse(null);

        String message = firstError == null
                ? "The submitted data is invalid"
                : firstError.getDefaultMessage();
        String field = firstError == null ? null : firstError.getField();

        String traceId = newTraceId();
        log.warn("[{}] VALIDATION_ERROR — {} ({})", traceId, message, field);

        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("VALIDATION_ERROR", message, field, traceId));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException exception) {
        String traceId = newTraceId();
        log.warn("[{}] VALIDATION_ERROR — unreadable request body", traceId, exception);

        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("VALIDATION_ERROR",
                        "The request body is unreadable or has the wrong data type", null, traceId));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleBadParameter(MethodArgumentTypeMismatchException exception) {
        String traceId = newTraceId();
        log.warn("[{}] VALIDATION_ERROR — parameter {} has an invalid format", traceId, exception.getName());

        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("VALIDATION_ERROR",
                        "Parameter %s has an invalid format".formatted(exception.getName()),
                        exception.getName(), traceId));
    }

    /**
     * Last safety net. Details go to the log only; the client gets a readable sentence plus a
     * traceId to quote, never a stack trace.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception exception) {
        String traceId = newTraceId();
        log.error("[{}] INTERNAL_ERROR", traceId, exception);

        return ResponseEntity.internalServerError()
                .body(ErrorResponse.of("INTERNAL_ERROR",
                        "The system hit an unexpected error, please contact an administrator with code " + traceId,
                        null, traceId));
    }

    private static String newTraceId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
