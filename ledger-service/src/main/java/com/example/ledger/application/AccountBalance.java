package com.example.ledger.application;

import com.example.ledger.domain.model.Account;
import com.example.ledger.domain.model.Money;

/** One account with its two period totals and the balance computed for its normal side. */
public record AccountBalance(Account account, Money totalDebit, Money totalCredit, Money balance) {
}
