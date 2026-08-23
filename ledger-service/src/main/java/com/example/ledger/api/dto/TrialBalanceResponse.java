package com.example.ledger.api.dto;

import java.time.LocalDate;
import java.util.List;

public record TrialBalanceResponse(
        LocalDate asOf,
        List<AccountTotals> accounts,
        String grandTotalDebit,
        String grandTotalCredit,
        boolean balanced) {

    public record AccountTotals(
            String accountNo,
            String accountName,
            String totalDebit,
            String totalCredit) {
    }
}
