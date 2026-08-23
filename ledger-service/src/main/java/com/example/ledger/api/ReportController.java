package com.example.ledger.api;

import com.example.ledger.api.dto.TrialBalanceResponse;
import com.example.ledger.application.ReportService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private final ReportService reportService;
    private final LedgerMapper mapper;

    public ReportController(ReportService reportService, LedgerMapper mapper) {
        this.reportService = reportService;
        this.mapper = mapper;
    }

    /**
     * Trial balance — callable any time to check whether the books are still sound.
     *
     * <p>{@code balanced} coming back false means the system has a bug, and this is where it shows.
     */
    @GetMapping("/trial-balance")
    public TrialBalanceResponse trialBalance(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {

        return mapper.toResponse(reportService.trialBalance(asOf));
    }
}
