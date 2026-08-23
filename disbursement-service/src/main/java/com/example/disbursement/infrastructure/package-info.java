/**
 * Infrastructure layer: in-memory storage, id generation, contract seeding, REST calls to the ledger.
 *
 * <p>{@code RestLedgerClient} maps ledger responses onto two distinct exceptions: a 4xx business
 * refusal and a 5xx/timeout unknown outcome. That split belongs here, next to the status code,
 * because the application layer decides the request status from it.
 */
package com.example.disbursement.infrastructure;
