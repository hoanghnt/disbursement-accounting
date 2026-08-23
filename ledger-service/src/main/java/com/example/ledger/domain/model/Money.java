package com.example.ledger.domain.model;

import com.example.ledger.domain.exception.CurrencyMismatchException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** A monetary amount. Immutable, always {@link BigDecimal}, never {@code double}. */
public record Money(BigDecimal amount, String currency) implements Comparable<Money> {

    /** VND has no minor unit: round to whole dong. */
    private static final int SCALE = 0;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    public static final String VND = "VND";

    public Money {
        Objects.requireNonNull(amount, "Amount must not be null");
        Objects.requireNonNull(currency, "Currency must not be null");

        // Round exactly once, here. One Money then serves both the debit and the credit side
        // without drifting by a dong (BR-15). Normalising the scale also keeps the record's
        // generated equals() correct: 100 and 100.00 are not equal as BigDecimal.
        amount = amount.setScale(SCALE, ROUNDING);
    }

    public static Money vnd(String raw) {
        return new Money(new BigDecimal(raw), VND);
    }

    public static Money vnd(long raw) {
        return new Money(BigDecimal.valueOf(raw), VND);
    }

    public static Money zero(String currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    public Money plus(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    public Money minus(Money other) {
        requireSameCurrency(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isGreaterThan(Money other) {
        return compareTo(other) > 0;
    }

    @Override
    public int compareTo(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount);
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "The amount being compared must not be null");
        if (!currency.equals(other.currency)) {
            throw new CurrencyMismatchException(currency, other.currency);
        }
    }

    /** Plain string for JSON, no grouping separators (contract doc 03 §0.1). */
    public String toPlainString() {
        return amount.toPlainString();
    }

    @Override
    public String toString() {
        return amount.toPlainString() + " " + currency;
    }
}
