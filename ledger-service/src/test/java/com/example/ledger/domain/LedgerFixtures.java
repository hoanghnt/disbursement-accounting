package com.example.ledger.domain;

import com.example.ledger.domain.model.Account;
import com.example.ledger.domain.model.AccountSource;
import com.example.ledger.domain.model.AccountStatus;
import com.example.ledger.domain.model.AccountType;
import com.example.ledger.domain.model.AccountingRule;
import com.example.ledger.domain.model.AmountSource;
import com.example.ledger.domain.model.EntrySide;
import com.example.ledger.domain.model.Money;
import com.example.ledger.domain.model.NormalBalance;
import com.example.ledger.domain.model.PostingCommand;
import com.example.ledger.domain.model.TransactionType;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Shared data for domain layer tests. */
public final class LedgerFixtures {

    public static final LocalDate TODAY = LocalDate.of(2026, 8, 18);

    public static final Account LOAN = new Account(
            "2111-0001", "Customer loans",
            AccountType.ASSET, NormalBalance.DEBIT, AccountStatus.ACTIVE, Money.VND);

    public static final Account DEPOSIT_A = new Account(
            "4211-0001", "Customer deposit — Nguyễn Văn A",
            AccountType.LIABILITY, NormalBalance.CREDIT, AccountStatus.ACTIVE, Money.VND);

    public static final Account DEPOSIT_B = new Account(
            "4211-0002", "Customer deposit — Trần Thị B",
            AccountType.LIABILITY, NormalBalance.CREDIT, AccountStatus.ACTIVE, Money.VND);

    /** A closed account, existing only in tests to set up the LB-05 case. */
    public static final Account CLOSED_DEPOSIT = new Account(
            "4211-0099", "Customer deposit — closed",
            AccountType.LIABILITY, NormalBalance.CREDIT, AccountStatus.CLOSED, Money.VND);

    public static final Account FEE_REVENUE = new Account(
            "7010-0001", "Service fee income",
            AccountType.REVENUE, NormalBalance.CREDIT, AccountStatus.ACTIVE, Money.VND);

    public static final List<Account> ALL_ACCOUNTS =
            List.of(LOAN, DEPOSIT_A, DEPOSIT_B, CLOSED_DEPOSIT, FEE_REVENUE);

    /** The real disbursement rule set, exactly as in contract doc 03 §1.10. */
    public static final List<AccountingRule> DISBURSEMENT_RULES = List.of(
            new AccountingRule(TransactionType.DISBURSEMENT, 1, EntrySide.DEBIT,
                    AccountSource.FIXED, "2111-0001", AmountSource.AMOUNT),
            new AccountingRule(TransactionType.DISBURSEMENT, 2, EntrySide.CREDIT,
                    AccountSource.FROM_REQUEST, "customerAccountNo", AmountSource.AMOUNT));

    public static PostingCommand disbursementOf(long amount, String customerAccountNo) {
        return new PostingCommand(
                "DR-2026-0001",
                TransactionType.DISBURSEMENT,
                TODAY,
                TODAY,
                Money.vnd(amount),
                customerAccountNo,
                Map.of("contractNo", "KU-2026-0007", "disbursementId", "DR-2026-0001"),
                "checker01");
    }

    private LedgerFixtures() {
    }
}
