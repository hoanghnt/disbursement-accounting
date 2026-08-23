/**
 * Application layer: create, approve, reject, retry and reverse use cases.
 *
 * <p>{@code LedgerClient} is declared here as an outbound port, so {@code ApprovalService} tests can
 * swap in a fake without starting a server.
 *
 * <p>The system's most valuable rule lives in {@code ApprovalService}: 4xx marks the request
 * {@code FAILED}, while 5xx or a timeout <b>keeps</b> it {@code POSTING} (BR-10).
 */
package com.example.disbursement.application;
