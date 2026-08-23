package com.example.disbursement.application;

import com.example.disbursement.domain.exception.DisbursementNotFoundException;
import com.example.disbursement.domain.model.DisbursementRequest;
import com.example.disbursement.domain.model.DisbursementStatus;
import com.example.disbursement.domain.repository.DisbursementRepository;
import com.example.disbursement.domain.repository.LoanContractRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Approve, reject, retry and reverse disbursement requests. */
@Service
public class ApprovalService {

    private static final Logger log = LoggerFactory.getLogger(ApprovalService.class);

    private final DisbursementRepository disbursementRepository;
    private final LoanContractRepository contractRepository;
    private final LedgerClient ledgerClient;
    private final Clock clock;

    public ApprovalService(DisbursementRepository disbursementRepository,
                           LoanContractRepository contractRepository,
                           LedgerClient ledgerClient,
                           Clock clock) {
        this.disbursementRepository = disbursementRepository;
        this.contractRepository = contractRepository;
        this.ledgerClient = ledgerClient;
        this.clock = clock;
    }

    /** Approves a request and posts it to the ledger straight away. */
    public DisbursementRequest approve(String disbursementId, String currentUserId, String comment) {
        // 1. Load the request, 404 if it does not exist.
        DisbursementRequest request = require(disbursementId);

        // 2. Move to APPROVED. State rules and the four-eyes rule (BR-07) live inside the object.
        request.approve(currentUserId, comment, now());

        // 3. Move to POSTING and save BEFORE the network call, so a lost connection leaves a trace.
        request.markPosting();
        disbursementRepository.save(request);

        // 4. Call the ledger and set the status from the outcome.
        return postToLedger(request, currentUserId);
    }

    /** Rejects a request. Never calls the ledger — there is nothing to post. */
    public DisbursementRequest reject(String disbursementId, String currentUserId, String reason) {
        // 1. Load the request.
        DisbursementRequest request = require(disbursementId);

        // 2. Move to REJECTED. State rules and the four-eyes rule (BR-07) live inside the object.
        request.reject(currentUserId, reason, now());

        // 3. Save. REJECTED is terminal, nothing follows.
        disbursementRepository.save(request);
        return request;
    }

    /** Re-sends a request that is stuck in POSTING to the ledger. */
    public DisbursementRequest retry(String disbursementId, String currentUserId) {
        // 1. Load the request.
        DisbursementRequest request = require(disbursementId);

        // 2. POSTING -> POSTING is a legal transition. A request that was never sent throws here (DL-07).
        request.markPosting();
        disbursementRepository.save(request);

        // 3. Call again with the same idempotency key, so no second entry can be written (BR-11).
        return postToLedger(request, currentUserId);
    }

    /** Cancels a posted request by having the ledger append a reversal entry. */
    public DisbursementRequest reverse(String disbursementId, String currentUserId, String reason) {
        // 1. Load and reject early if nothing was posted, saving a pointless network call.
        DisbursementRequest request = require(disbursementId);
        request.status().assertCanMoveTo(DisbursementStatus.REVERSED);

        // 2. The ledger appends the reversal. Failures here are NOT swallowed as they are on approve:
        //    the request stays POSTED, and the "REV-" + id key makes pressing cancel again safe.
        LedgerEntry reversal = ledgerClient.reverse(request, reason, currentUserId);
        log.info("Wrote reversal entry {} for request {}", reversal.journalEntryId(), disbursementId);

        // 3. Move to REVERSED and save.
        request.markReversed(reason);
        disbursementRepository.save(request);

        // 4. Reopen the contract so a new request can be raised against it.
        reopenContract(request);
        return request;
    }

    /** Calls the ledger and sets the request status from the kind of outcome received. */
    private DisbursementRequest postToLedger(DisbursementRequest request, String currentUserId) {
        try {
            // 1. Ledger answered 2xx: posted, and here is the entry id.
            LedgerEntry entry = ledgerClient.post(request, currentUserId);
            request.markPosted(entry.journalEntryId());
            markContractDisbursed(request);

        } catch (LedgerBusinessException e) {
            // 2. Ledger answered 4xx: refused with a reason, so we know it wrote nothing.
            log.warn("Ledger refused request {} with code {}", request.disbursementId(), e.code());
            request.markFailed(e.code());

        } catch (LedgerUnavailableException e) {
            // 3. Ledger 5xx or timeout: we do NOT know whether it wrote. Stay in POSTING so the
            //    operator can retry safely, instead of reporting failure for money that may already
            //    be on the books (BR-10).
            log.warn("Ledger did not respond for request {}, keeping POSTING so it can be retried",
                    request.disbursementId(), e);
        }

        // 4. Save on all three paths: path 3 changes no status, but approvedBy/approvedAt must persist.
        disbursementRepository.save(request);
        return request;
    }

    private void markContractDisbursed(DisbursementRequest request) {
        contractRepository.findByNo(request.contractNo()).ifPresent(contract -> {
            contract.markDisbursed();
            contractRepository.save(contract);
        });
    }

    private void reopenContract(DisbursementRequest request) {
        contractRepository.findByNo(request.contractNo()).ifPresent(contract -> {
            contract.reopen();
            contractRepository.save(contract);
        });
    }

    private DisbursementRequest require(String disbursementId) {
        return disbursementRepository.findById(disbursementId)
                .orElseThrow(() -> new DisbursementNotFoundException(disbursementId));
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
