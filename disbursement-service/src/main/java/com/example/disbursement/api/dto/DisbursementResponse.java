package com.example.disbursement.api.dto;

import com.example.disbursement.domain.model.DisbursementStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * A disbursement request as returned to the client (contract doc 03 §2.3).
 *
 * <p>Fields with no value yet, such as {@code approvedBy}, still appear as null to match the
 * contract examples. Only {@code preview} is dropped when empty, since it belongs to the detail
 * endpoint (§2.5) and the list must keep the §2.3 schema exactly.
 */
public record DisbursementResponse(
        String disbursementId,
        String contractNo,
        String customerName,
        String customerAccountNo,
        String amount,
        LocalDate valueDate,
        DisbursementStatus status,
        String note,
        String createdBy,
        OffsetDateTime createdAt,
        String approvedBy,
        OffsetDateTime approvedAt,
        String journalEntryId,
        String errorCode,
        @JsonInclude(JsonInclude.Include.NON_NULL) PreviewResponse preview) {
}
