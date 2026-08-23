package com.example.disbursement.domain.model;

import static com.example.disbursement.domain.DisbursementFixtures.CHECKER;
import static com.example.disbursement.domain.DisbursementFixtures.MAKER;
import static com.example.disbursement.domain.DisbursementFixtures.NOW;
import static com.example.disbursement.domain.DisbursementFixtures.commandOf;
import static com.example.disbursement.domain.DisbursementFixtures.seedContracts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.disbursement.domain.exception.InvalidStateTransitionException;
import com.example.disbursement.domain.exception.SelfApprovalNotAllowedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * State machine and four-eyes rule at the domain layer. DA-01 to DA-07 and DL-07 from test doc 04
 * are verified at the api and application layers (P4); here we verify the guards inside the object
 * itself, which no code path can bypass.
 */
class DisbursementRequestTest {

    @Test
    @DisplayName("A new request always starts at PENDING with no approver")
    void newRequestStartsPending() {
        DisbursementRequest request = newRequest();

        assertThat(request.status()).isEqualTo(DisbursementStatus.PENDING);
        assertThat(request.createdBy()).isEqualTo(MAKER);
        assertThat(request.approvedBy()).isNull();
        assertThat(request.journalEntryId()).isNull();
        assertThat(request.idempotencyKey()).isEqualTo("DR-2026-0001");
        assertThat(request.reversalIdempotencyKey()).isEqualTo("REV-DR-2026-0001");
    }

    @Test
    @DisplayName("Approval by someone else yields APPROVED and records the audit trail")
    void approvalByAnotherUserSucceeds() {
        DisbursementRequest request = newRequest();

        request.approve(CHECKER, "Documents checked", NOW);

        assertThat(request.status()).isEqualTo(DisbursementStatus.APPROVED);
        assertThat(request.approvedBy()).isEqualTo(CHECKER);
        assertThat(request.approvedAt()).isEqualTo(NOW);
        assertThat(request.decisionNote()).isEqualTo("Documents checked");
    }

    @Test
    @DisplayName("The creator may not approve their own request (BR-07)")
    void creatorCannotApproveOwnRequest() {
        DisbursementRequest request = newRequest();

        assertThatThrownBy(() -> request.approve(MAKER, "self approval", NOW))
                .isInstanceOf(SelfApprovalNotAllowedException.class)
                .satisfies(e -> assertThat(((SelfApprovalNotAllowedException) e).code())
                        .isEqualTo("SELF_APPROVAL_NOT_ALLOWED"));

        assertThat(request.status()).isEqualTo(DisbursementStatus.PENDING);
    }

    @Test
    @DisplayName("The creator may not reject their own request either (BR-07)")
    void creatorCannotRejectOwnRequest() {
        DisbursementRequest request = newRequest();

        assertThatThrownBy(() -> request.reject(MAKER, "changed my mind", NOW))
                .isInstanceOf(SelfApprovalNotAllowedException.class);
    }

    @Test
    @DisplayName("State is checked before the four-eyes rule, per the contract order (BR-08)")
    void stateIsCheckedBeforeSelfApproval() {
        DisbursementRequest request = newRequest();
        request.reject(CHECKER, "Wrong beneficiary account", NOW);

        // The creator approving a closed request: the error must be the invalid transition,
        // not self-approval — the request being closed is the real reason.
        assertThatThrownBy(() -> request.approve(MAKER, null, NOW))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    @DisplayName("Approving a REJECTED or POSTED request is blocked either way (BR-08)")
    void cannotApproveClosedRequests() {
        DisbursementRequest rejected = newRequest();
        rejected.reject(CHECKER, "Wrong account", NOW);
        assertThatThrownBy(() -> rejected.approve(CHECKER, null, NOW))
                .isInstanceOf(InvalidStateTransitionException.class);

        DisbursementRequest posted = postedRequest();
        assertThatThrownBy(() -> posted.approve(CHECKER, null, NOW))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    @DisplayName("An unapproved request cannot reach the ledger — the basis of DL-07 (BR-08)")
    void cannotStartPostingFromPending() {
        DisbursementRequest request = newRequest();

        assertThatThrownBy(request::markPosting)
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    @DisplayName("A request already POSTING can be sent again: retry is a legal transition (BR-10)")
    void postingCanBeRetried() {
        DisbursementRequest request = newRequest();
        request.approve(CHECKER, null, NOW);
        request.markPosting();

        request.markPosting();

        assertThat(request.status()).isEqualTo(DisbursementStatus.POSTING);
    }

    @Test
    @DisplayName("A successful posting stores the entry id; a failure stores the error code")
    void postedAndFailedKeepTheirEvidence() {
        DisbursementRequest posted = postedRequest();
        assertThat(posted.status()).isEqualTo(DisbursementStatus.POSTED);
        assertThat(posted.journalEntryId()).isEqualTo("JE-20260818-001");
        assertThat(posted.errorCode()).isNull();

        DisbursementRequest failed = newRequest();
        failed.approve(CHECKER, null, NOW);
        failed.markPosting();
        failed.markFailed("ACCOUNT_INACTIVE");

        assertThat(failed.status()).isEqualTo(DisbursementStatus.FAILED);
        assertThat(failed.errorCode()).isEqualTo("ACCOUNT_INACTIVE");
    }

    @Test
    @DisplayName("Only a POSTED request can be reversed, and terminal states are dead ends")
    void onlyPostedCanBeReversedAndTerminalStatesAreFinal() {
        DisbursementRequest posted = postedRequest();
        posted.markReversed("Customer requested cancellation");
        assertThat(posted.status()).isEqualTo(DisbursementStatus.REVERSED);

        DisbursementRequest pending = newRequest();
        assertThatThrownBy(() -> pending.markReversed("reversed too early"))
                .isInstanceOf(InvalidStateTransitionException.class);

        assertThat(DisbursementStatus.REVERSED.isTerminal()).isTrue();
        assertThat(DisbursementStatus.FAILED.isTerminal()).isTrue();
        assertThat(DisbursementStatus.REJECTED.isTerminal()).isTrue();
    }

    private static DisbursementRequest newRequest() {
        LoanContract contract = seedContracts().getFirst();
        return DisbursementRequest.create("DR-2026-0001", contract,
                commandOf(contract.contractNo(), 100_000_000L, "4211-0001"), NOW);
    }

    private static DisbursementRequest postedRequest() {
        DisbursementRequest request = newRequest();
        request.approve(CHECKER, null, NOW);
        request.markPosting();
        request.markPosted("JE-20260818-001");
        return request;
    }
}
