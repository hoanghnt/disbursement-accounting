package com.example.ledger.api;

import com.example.ledger.api.dto.JournalEntryResponse;
import com.example.ledger.api.dto.PostingPreviewRequest;
import com.example.ledger.api.dto.PostingRequest;
import com.example.ledger.application.PostingResult;
import com.example.ledger.application.PostingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/postings")
public class PostingController {

    private final PostingService postingService;
    private final LedgerMapper mapper;

    public PostingController(PostingService postingService, LedgerMapper mapper) {
        this.postingService = postingService;
        this.mapper = mapper;
    }

    /**
     * Posts an entry.
     *
     * <p>201 when newly created, 200 when the idempotency key already existed and this is the entry
     * written earlier. Telling the two apart is how the duplicate guard proves it ran.
     */
    @PostMapping
    public ResponseEntity<JournalEntryResponse> post(@Valid @RequestBody PostingRequest request) {
        PostingResult result = postingService.post(mapper.toCommand(request));

        return ResponseEntity
                .status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(mapper.toResponse(result.entry()));
    }

    /** Builds a preview entry for the approver. Writes nothing to the ledger. */
    @PostMapping("/preview")
    public JournalEntryResponse preview(@Valid @RequestBody PostingPreviewRequest request) {
        return mapper.toResponse(postingService.preview(mapper.toCommand(request)));
    }
}
