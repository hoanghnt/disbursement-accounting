package com.example.ledger.api;

import com.example.ledger.api.dto.AccountResponse;
import com.example.ledger.api.dto.JournalEntryResponse;
import com.example.ledger.api.dto.JournalLineResponse;
import com.example.ledger.api.dto.PostingPreviewRequest;
import com.example.ledger.api.dto.PostingRequest;
import com.example.ledger.api.dto.ReversalRequest;
import com.example.ledger.api.dto.TrialBalanceResponse;
import com.example.ledger.application.AccountBalance;
import com.example.ledger.application.TrialBalance;
import com.example.ledger.domain.exception.InvalidAmountException;
import com.example.ledger.domain.model.Account;
import com.example.ledger.domain.model.JournalEntry;
import com.example.ledger.domain.model.JournalLine;
import com.example.ledger.domain.model.Money;
import com.example.ledger.domain.model.PostingCommand;
import com.example.ledger.domain.model.ReversalCommand;
import com.example.ledger.domain.repository.AccountRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Translates between API contract DTOs and domain models.
 *
 * <p>Amounts cross this boundary as strings, and the string-to-{@link Money} conversion happens only
 * here, so the domain never has to deal with a malformed amount.
 */
@Component
public class LedgerMapper {

    private final AccountRepository accountRepository;
    private final Clock clock;

    public LedgerMapper(AccountRepository accountRepository, Clock clock) {
        this.accountRepository = accountRepository;
        this.clock = clock;
    }

    /**
     * Maps a posting request to a command.
     *
     * <p>Booking date is always today, read from the clock and never from the request: there is no
     * cut-off handling in scope, so nobody may back-date into a closed period.
     */
    public PostingCommand toCommand(PostingRequest request) {
        return new PostingCommand(
                request.idempotencyKey(),
                request.transactionType(),
                request.valueDate(),
                LocalDate.now(clock),
                toMoney(request.amount(), request.currency()),
                request.customerAccountNo(),
                request.reference(),
                request.createdBy());
    }

    public PostingCommand toCommand(PostingPreviewRequest request) {
        return new PostingCommand(
                null,
                request.transactionType(),
                request.valueDate(),
                LocalDate.now(clock),
                toMoney(request.amount(), request.currency()),
                request.customerAccountNo(),
                request.reference(),
                request.createdBy());
    }

    public ReversalCommand toCommand(ReversalRequest request) {
        return new ReversalCommand(request.idempotencyKey(), request.reason(), request.createdBy());
    }

    /** Parses an amount string into {@link Money}, rejecting anything the domain should never see. */
    private Money toMoney(String rawAmount, String currency) {
        // 1. Reject other currencies at the boundary, so a foreign currency cannot reach
        //    Money.plus and blow up as a 500 instead of a 400.
        if (!Money.VND.equals(currency)) {
            throw new InvalidAmountException(
                    "This system supports VND only, got " + currency, "currency");
        }

        // 2. Build from the string, never from a double: new BigDecimal(0.1) copies the binary
        //    rounding error of the double literal.
        BigDecimal value;
        try {
            value = new BigDecimal(rawAmount);
        } catch (NumberFormatException e) {
            throw new InvalidAmountException("Malformed amount: " + rawAmount);
        }

        // 3. Check positivity AFTER rounding, so "0.4" is caught here as INVALID_AMOUNT rather than
        //    slipping into the domain and surfacing as an unbalanced-entry error.
        Money money = new Money(value, currency);
        if (!money.isPositive()) {
            throw new InvalidAmountException("Amount must be greater than 0, got " + rawAmount);
        }
        return money;
    }

    public JournalEntryResponse toResponse(JournalEntry entry) {
        return new JournalEntryResponse(
                entry.journalEntryId(),
                entry.transactionType(),
                entry.valueDate(),
                entry.bookingDate(),
                entry.postedAt(),
                entry.isPreview() ? "PREVIEW" : "POSTED",
                entry.reference(),
                entry.lines().stream().map(this::toResponse).toList(),
                entry.totalDebit().toPlainString(),
                entry.totalCredit().toPlainString(),
                entry.reversalOf(),
                entry.reversedBy(),
                entry.createdBy());
    }

    private JournalLineResponse toResponse(JournalLine line) {
        return new JournalLineResponse(
                line.lineNo(),
                line.side(),
                line.accountNo(),
                accountName(line.accountNo()),
                line.amount().toPlainString());
    }

    public AccountResponse toResponse(AccountBalance balance) {
        Account account = balance.account();
        return new AccountResponse(
                account.accountNo(),
                account.accountName(),
                account.accountType(),
                account.normalBalance(),
                account.status(),
                account.currency(),
                balance.totalDebit().toPlainString(),
                balance.totalCredit().toPlainString(),
                balance.balance().toPlainString());
    }

    public TrialBalanceResponse toResponse(TrialBalance trialBalance) {
        List<TrialBalanceResponse.AccountTotals> accounts = trialBalance.accounts().stream()
                .map(balance -> new TrialBalanceResponse.AccountTotals(
                        balance.account().accountNo(),
                        balance.account().accountName(),
                        balance.totalDebit().toPlainString(),
                        balance.totalCredit().toPlainString()))
                .toList();

        return new TrialBalanceResponse(
                trialBalance.asOf(),
                accounts,
                trialBalance.grandTotalDebit().toPlainString(),
                trialBalance.grandTotalCredit().toPlainString(),
                trialBalance.balanced());
    }

    private String accountName(String accountNo) {
        return accountRepository.findByNo(accountNo)
                .map(Account::accountName)
                .orElse(null);
    }
}
