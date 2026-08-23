package com.example.disbursement.api.error;

import com.example.disbursement.application.LedgerBusinessException;
import com.example.disbursement.application.LedgerUnavailableException;
import com.example.disbursement.domain.exception.DisbursementDomainException;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Maps errors to the shared error shape in contract doc 03 §0.4.
 *
 * <p>Every business error carries its own code, so this needs one lookup table instead of a
 * {@code catch} branch per error type.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Error code table from contract doc 03 §2.11. */
    private static final Map<String, HttpStatus> STATUS_BY_CODE = Map.ofEntries(
            Map.entry("CONTRACT_NOT_FOUND", HttpStatus.NOT_FOUND),
            Map.entry("CONTRACT_NOT_APPROVED", HttpStatus.CONFLICT),
            Map.entry("CONTRACT_ALREADY_DISBURSED", HttpStatus.CONFLICT),
            Map.entry("INVALID_AMOUNT", HttpStatus.BAD_REQUEST),
            // Spring 7 renamed the 422 constant per RFC 9110; UNPROCESSABLE_ENTITY is deprecated.
            Map.entry("AMOUNT_EXCEEDS_LIMIT", HttpStatus.UNPROCESSABLE_CONTENT),
            Map.entry("ACCOUNT_NOT_FOUND", HttpStatus.NOT_FOUND),
            Map.entry("ACCOUNT_INACTIVE", HttpStatus.CONFLICT),
            Map.entry("SELF_APPROVAL_NOT_ALLOWED", HttpStatus.FORBIDDEN),
            Map.entry("INVALID_STATE_TRANSITION", HttpStatus.CONFLICT),
            // Missing from the doc 03 table; reported as a gap rather than amending a frozen contract.
            Map.entry("DISBURSEMENT_NOT_FOUND", HttpStatus.NOT_FOUND));

    @ExceptionHandler(DisbursementDomainException.class)
    public ResponseEntity<ErrorResponse> handleDomain(DisbursementDomainException exception) {
        HttpStatus status = STATUS_BY_CODE.getOrDefault(exception.code(), HttpStatus.BAD_REQUEST);

        String traceId = newTraceId();
        log.warn("[{}] {} — {}", traceId, exception.code(), exception.getMessage());

        return ResponseEntity.status(status).body(ErrorResponse.of(
                exception.code(), exception.getMessage(), exception.field(), traceId));
    }

    /**
     * The ledger is silent on the two flows that cannot swallow it: creating a request (which needs
     * the account lookup) and reversing one.
     *
     * <p>The approve flow does <b>not</b> reach here: there, silence keeps the request at
     * {@code POSTING} and still returns 200 with the real status (BR-10).
     */
    @ExceptionHandler(LedgerUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleLedgerUnavailable(LedgerUnavailableException exception) {
        String traceId = newTraceId();
        log.error("[{}] LEDGER_UNAVAILABLE", traceId, exception);

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ErrorResponse.of(
                "LEDGER_UNAVAILABLE",
                "Could not reach the ledger, please try again later", null, traceId));
    }

    /** A reasoned ledger refusal on the reversal flow: pass the ledger's own code through so it stays traceable. */
    @ExceptionHandler(LedgerBusinessException.class)
    public ResponseEntity<ErrorResponse> handleLedgerBusiness(LedgerBusinessException exception) {
        String traceId = newTraceId();
        log.warn("[{}] Ledger refused with code {}", traceId, exception.code());

        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponse.of(
                exception.code(), "The ledger refused the request: " + exception.code(), null, traceId));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponse> handleMissingHeader(MissingRequestHeaderException exception) {
        String traceId = newTraceId();
        log.warn("[{}] MISSING_USER_ID — missing header {}", traceId, exception.getHeaderName());

        return ResponseEntity.badRequest().body(ErrorResponse.of(
                "MISSING_USER_ID",
                "Missing header %s identifying the acting user".formatted(exception.getHeaderName()),
                exception.getHeaderName(), traceId));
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

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorResponse> handleUnreadableRequest(Exception exception) {
        String traceId = newTraceId();
        log.warn("[{}] VALIDATION_ERROR — {}", traceId, exception.getMessage());

        return ResponseEntity.badRequest().body(ErrorResponse.of("VALIDATION_ERROR",
                "The request body is unreadable or has the wrong data type", null, traceId));
    }

    /** Details go to the log only; the client gets a readable sentence plus a traceId to quote. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception exception) {
        String traceId = newTraceId();
        log.error("[{}] INTERNAL_ERROR", traceId, exception);

        return ResponseEntity.internalServerError().body(ErrorResponse.of("INTERNAL_ERROR",
                "The system hit an unexpected error, please contact an administrator with code " + traceId,
                null, traceId));
    }

    private static String newTraceId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
