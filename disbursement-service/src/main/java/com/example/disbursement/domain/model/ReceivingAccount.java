package com.example.disbursement.domain.model;

/**
 * The minimum description of a receiving account, just enough for the BR-06 check.
 *
 * <p>Balances and every other accounting attribute belong to the ledger; disbursement only needs to
 * know whether the account exists and is active. Keep what is needed instead of cloning the other
 * service's model.
 */
public record ReceivingAccount(String accountNo, boolean active) {
}
