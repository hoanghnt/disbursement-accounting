package com.example.ledger.domain.exception;

/** A rule row references a field the posting command does not have. A rule-table config error, not a user error. */
public class UnknownAccountRefException extends IllegalArgumentException {

    public UnknownAccountRefException(String accountRef) {
        super("Rule references a field that does not exist on the posting command: " + accountRef);
    }
}
