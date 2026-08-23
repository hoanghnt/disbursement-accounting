package com.example.disbursement.domain.model;

import com.example.disbursement.domain.exception.SelfApprovalNotAllowedException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * A disbursement request — the object that travels the whole state machine.
 *
 * <p>Every transition goes through {@link DisbursementStatus#assertCanMoveTo}, and the four-eyes
 * rule (BR-07) sits inside {@link #approve}. Both guards live in the object rather than in a
 * service, so there is no path around them.
 *
 * <p>Timestamps are passed in rather than read from {@code OffsetDateTime.now()} here: a domain
 * class that reads the system clock cannot be pinned down by a test.
 */
public final class DisbursementRequest {

    private final String disbursementId;
    private final String contractNo;
    private final String customerName;
    private final String customerAccountNo;
    private final Money amount;
    private final LocalDate valueDate;
    private final String note;
    private final String createdBy;
    private final OffsetDateTime createdAt;

    private volatile DisbursementStatus status;
    private volatile String approvedBy;
    private volatile OffsetDateTime approvedAt;
    private volatile String journalEntryId;
    private volatile String errorCode;

    // Approver comment, or the reason for a rejection or reversal. Not part of the response schema
    // in contract doc 03 §2.3 so it is never returned, but kept for a complete audit trail.
    private volatile String decisionNote;

    private DisbursementRequest(String disbursementId, String contractNo, String customerName,
                                String customerAccountNo, Money amount, LocalDate valueDate,
                                String note, String createdBy, OffsetDateTime createdAt) {
        this.disbursementId = Objects.requireNonNull(disbursementId, "Disbursement id must not be null");
        this.contractNo = Objects.requireNonNull(contractNo, "Contract number must not be null");
        this.customerName = Objects.requireNonNull(customerName, "Customer name must not be null");
        this.customerAccountNo =
                Objects.requireNonNull(customerAccountNo, "Receiving account must not be null");
        this.amount = Objects.requireNonNull(amount, "Amount must not be null");
        this.valueDate = Objects.requireNonNull(valueDate, "Value date must not be null");
        this.note = note;
        this.createdBy = Objects.requireNonNull(createdBy, "Creator must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "Creation timestamp must not be null");
        this.status = DisbursementStatus.PENDING;
    }

    /** A new request always starts at {@code PENDING}: there is no draft state in this system. */
    public static DisbursementRequest create(String disbursementId, LoanContract contract,
                                             NewDisbursementCommand command, OffsetDateTime createdAt) {
        return new DisbursementRequest(
                disbursementId,
                contract.contractNo(),
                contract.customerName(),
                command.customerAccountNo(),
                command.amount(),
                command.valueDate(),
                command.note(),
                command.createdBy(),
                createdAt);
    }

    /** Approves the request. */
    public void approve(String currentUserId, String comment, OffsetDateTime at) {
        // 1. State first, then the four-eyes rule — the order in contract doc 03 §2.6. Reversed,
        //    a closed request would report a self-approval error, which points at the wrong cause.
        status.assertCanMoveTo(DisbursementStatus.APPROVED);
        assertNotSelfDecision(currentUserId);

        // 2. Record who decided and when.

        this.status = DisbursementStatus.APPROVED;
        this.approvedBy = currentUserId;
        this.approvedAt = at;
        this.decisionNote = comment;
    }

    /** Rejects the request. Same two guards, same order, as {@link #approve}. */
    public void reject(String currentUserId, String reason, OffsetDateTime at) {
        status.assertCanMoveTo(DisbursementStatus.REJECTED);
        assertNotSelfDecision(currentUserId);

        this.status = DisbursementStatus.REJECTED;
        this.approvedBy = currentUserId;
        this.approvedAt = at;
        this.decisionNote = reason;
    }

    /** Starts a ledger call. Callable again while already {@code POSTING}, because retrying is legal. */
    public void markPosting() {
        status.assertCanMoveTo(DisbursementStatus.POSTING);
        this.status = DisbursementStatus.POSTING;
    }

    public void markPosted(String journalEntryId) {
        status.assertCanMoveTo(DisbursementStatus.POSTED);
        this.journalEntryId =
                Objects.requireNonNull(journalEntryId, "Journal entry id must not be null");
        this.errorCode = null;
        this.status = DisbursementStatus.POSTED;
    }

    public void markFailed(String errorCode) {
        status.assertCanMoveTo(DisbursementStatus.FAILED);
        this.errorCode = errorCode;
        this.status = DisbursementStatus.FAILED;
    }

    public void markReversed(String reason) {
        status.assertCanMoveTo(DisbursementStatus.REVERSED);
        this.decisionNote = reason;
        this.status = DisbursementStatus.REVERSED;
    }

    private void assertNotSelfDecision(String currentUserId) {
        if (createdBy.equals(currentUserId)) {
            throw new SelfApprovalNotAllowedException(disbursementId, currentUserId);
        }
    }

    /** The ledger idempotency key is the request id itself, so any number of retries is safe. */
    public String idempotencyKey() {
        return disbursementId;
    }

    /** Reversal key, also derived from the id: a random key would allow a second reversal entry. */
    public String reversalIdempotencyKey() {
        return "REV-" + disbursementId;
    }

    public String disbursementId() {
        return disbursementId;
    }

    public String contractNo() {
        return contractNo;
    }

    public String customerName() {
        return customerName;
    }

    public String customerAccountNo() {
        return customerAccountNo;
    }

    public Money amount() {
        return amount;
    }

    public LocalDate valueDate() {
        return valueDate;
    }

    public String note() {
        return note;
    }

    public String createdBy() {
        return createdBy;
    }

    public OffsetDateTime createdAt() {
        return createdAt;
    }

    public DisbursementStatus status() {
        return status;
    }

    public String approvedBy() {
        return approvedBy;
    }

    public OffsetDateTime approvedAt() {
        return approvedAt;
    }

    public String journalEntryId() {
        return journalEntryId;
    }

    public String errorCode() {
        return errorCode;
    }

    public String decisionNote() {
        return decisionNote;
    }

    @Override
    public String toString() {
        return "DisbursementRequest[%s %s %s %s]".formatted(
                disbursementId, contractNo, amount, status);
    }
}
