package com.example.disbursement.infrastructure.ledger;

import com.example.disbursement.application.LedgerBusinessException;
import com.example.disbursement.application.LedgerClient;
import com.example.disbursement.application.LedgerEntry;
import com.example.disbursement.application.LedgerLine;
import com.example.disbursement.application.LedgerUnavailableException;
import com.example.disbursement.domain.model.DisbursementRequest;
import com.example.disbursement.domain.model.Money;
import com.example.disbursement.domain.model.ReceivingAccount;
import com.example.disbursement.domain.service.ReceivingAccountLookup;
import com.example.disbursement.infrastructure.ledger.dto.LedgerAccountPayload;
import com.example.disbursement.infrastructure.ledger.dto.LedgerEntryPayload;
import com.example.disbursement.infrastructure.ledger.dto.LedgerErrorPayload;
import com.example.disbursement.infrastructure.ledger.dto.LedgerPostingPayload;
import com.example.disbursement.infrastructure.ledger.dto.LedgerPreviewPayload;
import com.example.disbursement.infrastructure.ledger.dto.LedgerReversalPayload;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * REST implementation of the outbound port to the ledger.
 *
 * <p>Its most important job is not making HTTP calls but <b>classifying failures</b>:
 *
 * <table border="1">
 *   <caption>Response mapping</caption>
 *   <tr><td>2xx</td><td>return the entry</td></tr>
 *   <tr><td>4xx</td><td>{@link LedgerBusinessException} — we know the ledger wrote nothing</td></tr>
 *   <tr><td>5xx, timeout, IOException</td><td>{@link LedgerUnavailableException} — we do not know</td></tr>
 * </table>
 *
 * <p>Mixing the two up means reporting the wrong outcome for real money, which is why the split
 * happens here, next to the status code, rather than being guessed at a higher layer.
 *
 * <p>This class also serves as {@link ReceivingAccountLookup} for the BR-06 check: one connection
 * and one failure taxonomy, so nothing can disagree about whether the ledger is reachable.
 */
@Component
public class RestLedgerClient implements LedgerClient, ReceivingAccountLookup {

    private static final Logger log = LoggerFactory.getLogger(RestLedgerClient.class);

    private static final String POSTINGS = "/api/v1/postings";
    private static final String PREVIEW = "/api/v1/postings/preview";
    private static final String TRANSACTION_TYPE = "DISBURSEMENT";

    private final RestClient restClient;

    public RestLedgerClient(RestClient ledgerRestClient) {
        this.restClient = ledgerRestClient;
    }

    @Override
    public LedgerEntry post(DisbursementRequest request, String createdBy) {
        LedgerPostingPayload payload = new LedgerPostingPayload(
                request.idempotencyKey(),
                TRANSACTION_TYPE,
                request.valueDate(),
                Money.VND,
                request.amount().toPlainString(),
                request.customerAccountNo(),
                Map.of("contractNo", request.contractNo(),
                        "disbursementId", request.disbursementId()),
                createdBy);

        return call("posting request " + request.disbursementId(),
                () -> restClient.post()
                        .uri(POSTINGS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(payload)
                        .retrieve()
                        .body(LedgerEntryPayload.class));
    }

    @Override
    public LedgerEntry reverse(DisbursementRequest request, String reason, String createdBy) {
        LedgerReversalPayload payload =
                new LedgerReversalPayload(request.reversalIdempotencyKey(), reason, createdBy);

        return call("reversing entry " + request.journalEntryId(),
                () -> restClient.post()
                        .uri("/api/v1/journal-entries/{id}/reversal", request.journalEntryId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(payload)
                        .retrieve()
                        .body(LedgerEntryPayload.class));
    }

    @Override
    public Optional<LedgerEntry> preview(DisbursementRequest request) {
        LedgerPreviewPayload payload = new LedgerPreviewPayload(
                TRANSACTION_TYPE,
                request.valueDate(),
                Money.VND,
                request.amount().toPlainString(),
                request.customerAccountNo(),
                Map.of("contractNo", request.contractNo(),
                        "disbursementId", request.disbursementId()),
                request.createdBy());

        try {
            return Optional.of(call("previewing the entry for request " + request.disbursementId(),
                    () -> restClient.post()
                            .uri(PREVIEW)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(payload)
                            .retrieve()
                            .body(LedgerEntryPayload.class)));

        } catch (LedgerBusinessException | LedgerUnavailableException e) {
            // A failed preview must not take the whole detail screen down with it.
            log.warn("Could not load the preview entry for request {}: {}",
                    request.disbursementId(), e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public Optional<ReceivingAccount> find(String accountNo) {
        try {
            LedgerAccountPayload payload = restClient.get()
                    .uri("/api/v1/accounts/{accountNo}", accountNo)
                    .retrieve()
                    .body(LedgerAccountPayload.class);

            return payload == null
                    ? Optional.empty()
                    : Optional.of(new ReceivingAccount(payload.accountNo(), payload.isActive()));

        } catch (HttpClientErrorException.NotFound e) {
            // "No such account" is a valid answer, not an outage. Returning empty lets the
            // validator report ACCOUNT_NOT_FOUND instead of a system error.
            return Optional.empty();

        } catch (HttpServerErrorException | ResourceAccessException e) {
            throw new LedgerUnavailableException(
                    "Could not look up account " + accountNo + " because the ledger did not respond", e);
        }
    }

    /** Wraps one ledger call and sorts the failure into the three groups from the class javadoc. */
    private LedgerEntry call(String what, Supplier<LedgerEntryPayload> invocation) {
        try {
            LedgerEntryPayload payload = invocation.get();

            // An empty body counts as "we do not know", not as a refusal: something cut the
            // response short, which is no evidence that the ledger skipped the write.
            if (payload == null) {
                throw new LedgerUnavailableException(
                        "Ledger returned an empty body while " + what, null);
            }
            return toLedgerEntry(payload);

        } catch (HttpClientErrorException e) {
            // 4xx: the ledger read the request, decided, and refused. It wrote nothing.
            throw new LedgerBusinessException(codeOf(e),
                    "Ledger refused while %s: %s".formatted(what, e.getStatusCode()), e);

        } catch (HttpServerErrorException | ResourceAccessException e) {
            // 5xx and connection failures share one group: no certain answer either way. A 5xx in
            // particular may arrive after the ledger already wrote.
            throw new LedgerUnavailableException(
                    "Ledger did not respond while " + what, e);
        }
    }

    /**
     * Reads the business error code out of a 4xx response body.
     *
     * <p>If the ledger returns 4xx without a readable code, this still has to produce one: the
     * request is about to be marked {@code FAILED} and the user needs something to quote.
     */
    private String codeOf(RestClientResponseException e) {
        try {
            LedgerErrorPayload body = e.getResponseBodyAs(LedgerErrorPayload.class);
            if (body != null && body.code() != null) {
                return body.code();
            }
        } catch (RuntimeException ignored) {
            log.warn("Could not read the error code from the ledger {} response", e.getStatusCode());
        }
        return "LEDGER_REJECTED";
    }

    private static LedgerEntry toLedgerEntry(LedgerEntryPayload payload) {
        List<LedgerLine> lines = payload.lines() == null ? List.of() : payload.lines().stream()
                .map(line -> new LedgerLine(line.lineNo(), line.side(), line.accountNo(),
                        line.accountName(), line.amount()))
                .toList();

        return new LedgerEntry(payload.journalEntryId(), lines,
                payload.totalDebit(), payload.totalCredit());
    }
}
