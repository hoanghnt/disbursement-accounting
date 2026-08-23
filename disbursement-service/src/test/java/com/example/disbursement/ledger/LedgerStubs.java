package com.example.disbursement.ledger;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import com.github.tomakehurst.wiremock.WireMockServer;

/** Stubbed ledger responses used by the DA and DL test groups. */
public final class LedgerStubs {

    public static final String POSTINGS = "/api/v1/postings";
    public static final String PREVIEW = "/api/v1/postings/preview";
    public static final String JOURNAL_ENTRY_ID = "JE-20260818-001";

    /** Receiving account exists and is active — the BR-06 condition at request creation. */
    public static void accountIsActive(WireMockServer ledger, String accountNo) {
        ledger.stubFor(get(urlEqualTo("/api/v1/accounts/" + accountNo))
                .willReturn(okJson("""
                        {"accountNo":"%s","accountName":"Customer deposit","status":"ACTIVE"}
                        """.formatted(accountNo))));
    }

    public static void accountNotFound(WireMockServer ledger, String accountNo) {
        ledger.stubFor(get(urlEqualTo("/api/v1/accounts/" + accountNo))
                .willReturn(aResponse().withStatus(404)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"code":"ACCOUNT_NOT_FOUND","message":"Account not found"}
                                """)));
    }

    public static void ledgerIsDownForAccountLookup(WireMockServer ledger) {
        ledger.stubFor(get(urlPathMatching("/api/v1/accounts/.*"))
                .willReturn(aResponse().withStatus(503)));
    }

    /** A successful first posting. */
    public static void postingCreated(WireMockServer ledger) {
        ledger.stubFor(post(urlEqualTo(POSTINGS))
                .willReturn(aResponse().withStatus(201)
                        .withHeader("Content-Type", "application/json")
                        .withBody(entryBody(JOURNAL_ENTRY_ID))));
    }

    /** Idempotency key already used: the ledger answers 200 with the entry written earlier. */
    public static void postingAlreadyExists(WireMockServer ledger, String journalEntryId) {
        ledger.stubFor(post(urlEqualTo(POSTINGS))
                .willReturn(okJson(entryBody(journalEntryId))));
    }

    public static void postingRejected(WireMockServer ledger, int status, String code) {
        ledger.stubFor(post(urlEqualTo(POSTINGS))
                .willReturn(aResponse().withStatus(status)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"code":"%s","message":"The ledger refused","traceId":"abc12345"}
                                """.formatted(code))));
    }

    public static void postingTimesOut(WireMockServer ledger, int delayMillis) {
        ledger.stubFor(post(urlEqualTo(POSTINGS))
                .willReturn(aResponse().withStatus(201)
                        .withHeader("Content-Type", "application/json")
                        .withBody(entryBody(JOURNAL_ENTRY_ID))
                        .withFixedDelay(delayMillis)));
    }

    public static void postingServerError(WireMockServer ledger) {
        ledger.stubFor(post(urlEqualTo(POSTINGS))
                .willReturn(aResponse().withStatus(503)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"code":"INTERNAL_ERROR","message":"The ledger is failing"}
                                """)));
    }

    public static void previewAvailable(WireMockServer ledger) {
        ledger.stubFor(post(urlEqualTo(PREVIEW)).willReturn(okJson(previewBody())));
    }

    public static void previewUnavailable(WireMockServer ledger) {
        ledger.stubFor(post(urlEqualTo(PREVIEW)).willReturn(aResponse().withStatus(503)));
    }

    public static void reversalCreated(WireMockServer ledger, String originalEntryId) {
        ledger.stubFor(post(urlEqualTo("/api/v1/journal-entries/" + originalEntryId + "/reversal"))
                .willReturn(aResponse().withStatus(201)
                        .withHeader("Content-Type", "application/json")
                        .withBody(entryBody("JE-20260818-002"))));
    }

    private static String entryBody(String journalEntryId) {
        return """
                {
                  "journalEntryId": "%s",
                  "transactionType": "DISBURSEMENT",
                  "valueDate": "2026-08-18",
                  "bookingDate": "2026-08-18",
                  "postedAt": "2026-08-18T13:45:12+07:00",
                  "status": "POSTED",
                  "lines": [
                    {"lineNo":1,"side":"DEBIT","accountNo":"2111-0001","accountName":"Customer loans","amount":"100000000"},
                    {"lineNo":2,"side":"CREDIT","accountNo":"4211-0001","accountName":"Customer deposit","amount":"100000000"}
                  ],
                  "totalDebit": "100000000",
                  "totalCredit": "100000000",
                  "createdBy": "checker01"
                }
                """.formatted(journalEntryId);
    }

    private static String previewBody() {
        return """
                {
                  "journalEntryId": null,
                  "status": "PREVIEW",
                  "lines": [
                    {"lineNo":1,"side":"DEBIT","accountNo":"2111-0001","accountName":"Customer loans","amount":"100000000"},
                    {"lineNo":2,"side":"CREDIT","accountNo":"4211-0001","accountName":"Customer deposit","amount":"100000000"}
                  ],
                  "totalDebit": "100000000",
                  "totalCredit": "100000000"
                }
                """;
    }

    private LedgerStubs() {
    }
}
