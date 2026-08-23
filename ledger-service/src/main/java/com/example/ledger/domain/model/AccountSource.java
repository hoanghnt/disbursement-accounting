package com.example.ledger.domain.model;

/** Where a line takes its account number from: fixed in the rule, or read from the posting command. */
public enum AccountSource {
    FIXED,
    FROM_REQUEST
}
