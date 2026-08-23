package com.example.ledger.api;

import com.example.ledger.api.dto.AccountResponse;
import com.example.ledger.application.ReportService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final ReportService reportService;
    private final LedgerMapper mapper;

    public AccountController(ReportService reportService, LedgerMapper mapper) {
        this.reportService = reportService;
        this.mapper = mapper;
    }

    /** Accounts with balances, always recomputed from the lines rather than read from a stored column. */
    @GetMapping
    public List<AccountResponse> list() {
        return reportService.accountBalances().stream()
                .map(mapper::toResponse)
                .toList();
    }

    @GetMapping("/{accountNo}")
    public AccountResponse get(@PathVariable String accountNo) {
        return mapper.toResponse(reportService.accountBalance(accountNo));
    }
}
