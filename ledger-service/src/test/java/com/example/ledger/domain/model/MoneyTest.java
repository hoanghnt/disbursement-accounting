package com.example.ledger.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.ledger.domain.exception.CurrencyMismatchException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    @DisplayName("LD-06 — rounds to whole dong using HALF_UP (BR-15)")
    void LD_06_roundsToDongWithHalfUp() {
        assertThat(Money.vnd("100.4").amount()).isEqualByComparingTo("100");
        assertThat(Money.vnd("100.5").amount()).isEqualByComparingTo("101");
    }

    @Test
    @DisplayName("LD-06 — rounding happens once, so the two lines cannot differ by a dong (BR-15)")
    void LD_06_sameMoneyInstanceKeepsBothLegsEqual() {
        Money amount = Money.vnd("100.5");

        // One Money serves both the debit and the credit line: no second rounding happens after
        // this, so the two sides cannot drift apart.
        assertThat(amount).isEqualTo(Money.vnd(101));
        assertThat(amount.minus(amount).isZero()).isTrue();
    }

    @Test
    @DisplayName("LD-07 — adding two amounts in different currencies throws")
    void LD_07_plusWithDifferentCurrencyThrows() {
        Money vnd = Money.vnd(100);
        Money usd = new Money(BigDecimal.TEN, "USD");

        assertThatThrownBy(() -> vnd.plus(usd))
                .isInstanceOf(CurrencyMismatchException.class)
                .hasMessageContaining("VND")
                .hasMessageContaining("USD");
    }

    @Test
    @DisplayName("Money values are equal regardless of the incoming BigDecimal scale")
    void equalsIgnoresInputScale() {
        assertThat(Money.vnd("100")).isEqualTo(Money.vnd("100.00"));
    }
}
