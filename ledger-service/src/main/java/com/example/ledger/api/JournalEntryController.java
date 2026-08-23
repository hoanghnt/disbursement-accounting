package com.example.ledger.api;

import com.example.ledger.api.dto.JournalEntryResponse;
import com.example.ledger.api.dto.PageResponse;
import com.example.ledger.api.dto.ReversalRequest;
import com.example.ledger.application.PageResult;
import com.example.ledger.application.PostingResult;
import com.example.ledger.application.ReportService;
import com.example.ledger.application.ReversalService;
import com.example.ledger.domain.model.JournalEntry;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/journal-entries")
public class JournalEntryController {

    private final ReversalService reversalService;
    private final ReportService reportService;
    private final LedgerMapper mapper;

    public JournalEntryController(ReversalService reversalService,
                                  ReportService reportService,
                                  LedgerMapper mapper) {
        this.reversalService = reversalService;
        this.reportService = reportService;
        this.mapper = mapper;
    }

    /** Reverses an entry. The original is not modified, only tagged with {@code reversedBy}. */
    @PostMapping("/{journalEntryId}/reversal")
    public ResponseEntity<JournalEntryResponse> reverse(
            @PathVariable String journalEntryId,
            @Valid @RequestBody ReversalRequest request) {

        PostingResult result = reversalService.reverse(journalEntryId, mapper.toCommand(request));

        return ResponseEntity
                .status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(mapper.toResponse(result.entry()));
    }

    @GetMapping
    public PageResponse<JournalEntryResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String accountNo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        PageResult<JournalEntry> result = reportService.findEntries(from, to, accountNo, page, size);

        return new PageResponse<>(
                result.content().stream().map(mapper::toResponse).toList(),
                result.page(),
                result.size(),
                result.totalElements());
    }

    @GetMapping("/{journalEntryId}")
    public JournalEntryResponse get(@PathVariable String journalEntryId) {
        return mapper.toResponse(reportService.findEntry(journalEntryId));
    }
}
