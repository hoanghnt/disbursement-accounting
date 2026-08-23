package com.example.disbursement.domain;

import com.example.disbursement.domain.model.ContractStatus;
import com.example.disbursement.domain.model.LoanContract;
import com.example.disbursement.domain.model.Money;
import com.example.disbursement.domain.model.NewDisbursementCommand;
import com.example.disbursement.domain.model.ReceivingAccount;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared data for domain layer tests.
 *
 * <p>Contracts are mutable, so each test needs fresh instances rather than shared constants — one
 * test marking a contract disbursed would break the next one.
 */
public final class DisbursementFixtures {

    public static final LocalDate TODAY = LocalDate.of(2026, 8, 18);
    public static final OffsetDateTime NOW =
            OffsetDateTime.of(2026, 8, 18, 13, 40, 2, 0, ZoneOffset.ofHours(7));

    public static final String MAKER = "maker01";
    public static final String CHECKER = "checker01";

    /** Seed contracts per contract doc 03 §2.10. */
    public static List<LoanContract> seedContracts() {
        return List.of(
                new LoanContract("KU-2026-0007", "Nguyễn Văn A", "4211-0001",
                        Money.vnd(150_000_000L), ContractStatus.APPROVED, false),
                new LoanContract("KU-2026-0008", "Trần Thị B", "4211-0002",
                        Money.vnd(500_000_000L), ContractStatus.APPROVED, false),
                new LoanContract("KU-2026-0009", "Lê Văn C", "4211-0003",
                        Money.vnd(80_000_000L), ContractStatus.DRAFT, false),
                new LoanContract("KU-2026-0010", "Nguyễn Văn A", "4211-0001",
                        Money.vnd(200_000_000L), ContractStatus.CLOSED, false));
    }

    /** Accounts the stubbed ledger returns. {@code 4211-0099} is a closed account. */
    public static Map<String, ReceivingAccount> ledgerAccounts() {
        Map<String, ReceivingAccount> accounts = new LinkedHashMap<>();
        accounts.put("4211-0001", new ReceivingAccount("4211-0001", true));
        accounts.put("4211-0002", new ReceivingAccount("4211-0002", true));
        accounts.put("4211-0003", new ReceivingAccount("4211-0003", true));
        accounts.put("4211-0099", new ReceivingAccount("4211-0099", false));
        return accounts;
    }

    public static NewDisbursementCommand commandOf(String contractNo, long amount, String accountNo) {
        return new NewDisbursementCommand(
                contractNo, Money.vnd(amount), accountNo, TODAY,
                "Disbursement for contract " + contractNo, MAKER);
    }

    private DisbursementFixtures() {
    }
}
