package com.example.ledger.domain.model;

/**
 * The side on which an account's balance increases.
 *
 * <p>Assets and expenses increase on the debit side; liabilities, equity and revenue on the credit
 * side. This drives the balance formula — see {@code BalanceCalculator}.
 */
public enum NormalBalance {
    DEBIT,
    CREDIT
}
