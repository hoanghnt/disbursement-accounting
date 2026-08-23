package com.example.disbursement.application;

import com.example.disbursement.domain.exception.DisbursementNotFoundException;
import com.example.disbursement.domain.model.DisbursementRequest;
import com.example.disbursement.domain.model.DisbursementStatus;
import com.example.disbursement.domain.model.LoanContract;
import com.example.disbursement.domain.model.NewDisbursementCommand;
import com.example.disbursement.domain.repository.DisbursementRepository;
import com.example.disbursement.domain.repository.LoanContractRepository;
import com.example.disbursement.domain.service.DisbursementIdGenerator;
import com.example.disbursement.domain.service.DisbursementValidator;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Request creation plus the read side: contracts, request list, request detail. */
@Service
public class DisbursementService {

    private final DisbursementRepository disbursementRepository;
    private final LoanContractRepository contractRepository;
    private final DisbursementValidator validator;
    private final DisbursementIdGenerator idGenerator;
    private final LedgerClient ledgerClient;
    private final Clock clock;

    public DisbursementService(DisbursementRepository disbursementRepository,
                               LoanContractRepository contractRepository,
                               DisbursementValidator validator,
                               DisbursementIdGenerator idGenerator,
                               LedgerClient ledgerClient,
                               Clock clock) {
        this.disbursementRepository = disbursementRepository;
        this.contractRepository = contractRepository;
        this.validator = validator;
        this.idGenerator = idGenerator;
        this.ledgerClient = ledgerClient;
        this.clock = clock;
    }

    /** Creates a request once all six checks BR-01 through BR-06 have passed. */
    public DisbursementRequest create(NewDisbursementCommand command) {
        // 1. Validate first. A failed check throws before anything is stored, so a rejected
        //    attempt leaves no record behind.
        LoanContract contract = validator.validate(command);

        // 2. Build at PENDING, with the id that will double as the ledger idempotency key.
        DisbursementRequest request = DisbursementRequest.create(
                idGenerator.next(), contract, command,
                OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));

        // 3. Store.
        disbursementRepository.save(request);
        return request;
    }

    public List<LoanContract> contracts() {
        return contractRepository.findAll();
    }

    public PageResult<DisbursementRequest> find(DisbursementStatus status, String contractNo,
                                                int page, int size) {
        List<DisbursementRequest> matched = disbursementRepository.findAll().stream()
                .filter(request -> status == null || request.status() == status)
                .filter(request -> contractNo == null || request.contractNo().equals(contractNo))
                .toList();

        List<DisbursementRequest> content = matched.stream()
                .skip((long) page * size)
                .limit(size)
                .toList();

        return new PageResult<>(content, page, size, matched.size());
    }

    /**
     * Request detail, with a preview entry while the request is still awaiting approval.
     *
     * <p>An approver must see the entry before money moves — a required step in banking, not a
     * decoration. It must not break the screen either: if the ledger is silent the preview is
     * simply absent and the rest still renders.
     */
    public DisbursementDetail detail(String disbursementId) {
        // 1. Load the request, 404 if it does not exist.
        DisbursementRequest request = disbursementRepository.findById(disbursementId)
                .orElseThrow(() -> new DisbursementNotFoundException(disbursementId));

        // 2. Only PENDING requests get a preview; anything else has already been decided.
        LedgerEntry preview = request.status() == DisbursementStatus.PENDING
                ? ledgerClient.preview(request).orElse(null)
                : null;

        return new DisbursementDetail(request, preview);
    }

    public Optional<DisbursementRequest> findById(String disbursementId) {
        return disbursementRepository.findById(disbursementId);
    }
}
