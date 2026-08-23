package com.example.ledger.domain.model;

/**
 * Where a line takes its amount from.
 *
 * <p>Only one value today, so the rule table can vary the <b>number of lines</b> but not the
 * <b>amount per line</b>. A real fee line would need a {@code FEE} constant here plus a fee field
 * on {@code PostingCommand}; fees are out of scope (requirements doc 01 §1).
 */
public enum AmountSource {
    AMOUNT
}
