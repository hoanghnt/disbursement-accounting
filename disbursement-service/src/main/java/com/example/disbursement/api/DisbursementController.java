package com.example.disbursement.api;

import com.example.disbursement.api.dto.ApproveRequest;
import com.example.disbursement.api.dto.CreateDisbursementRequest;
import com.example.disbursement.api.dto.DisbursementResponse;
import com.example.disbursement.api.dto.PageResponse;
import com.example.disbursement.api.dto.ReasonRequest;
import com.example.disbursement.application.ApprovalService;
import com.example.disbursement.application.DisbursementDetail;
import com.example.disbursement.application.DisbursementService;
import com.example.disbursement.application.PageResult;
import com.example.disbursement.domain.model.DisbursementRequest;
import com.example.disbursement.domain.model.DisbursementStatus;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * User identity comes from the {@code X-User-Id} header. There is no authentication layer behind it,
 * so a missing header returns {@code 400 MISSING_USER_ID} rather than {@code 401} — a 401 would
 * suggest an authentication mechanism that does not exist.
 */
@RestController
@RequestMapping("/api/v1/disbursements")
public class DisbursementController {

    private final DisbursementService disbursementService;
    private final ApprovalService approvalService;
    private final DisbursementMapper mapper;

    public DisbursementController(DisbursementService disbursementService,
                                  ApprovalService approvalService,
                                  DisbursementMapper mapper) {
        this.disbursementService = disbursementService;
        this.approvalService = approvalService;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<DisbursementResponse> create(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody CreateDisbursementRequest request) {

        DisbursementRequest created = disbursementService.create(mapper.toCommand(request, userId));

        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(created));
    }

    @GetMapping
    public PageResponse<DisbursementResponse> list(
            @RequestParam(required = false) DisbursementStatus status,
            @RequestParam(required = false) String contractNo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        PageResult<DisbursementRequest> result =
                disbursementService.find(status, contractNo, page, size);

        return new PageResponse<>(
                result.content().stream().map(mapper::toResponse).toList(),
                result.page(),
                result.size(),
                result.totalElements());
    }

    /** Detail, including the preview entry while the request is still pending (UC-02). */
    @GetMapping("/{disbursementId}")
    public DisbursementResponse detail(@PathVariable String disbursementId) {
        DisbursementDetail detail = disbursementService.detail(disbursementId);
        return mapper.toResponse(detail.request(), detail.preview());
    }

    /**
     * Approves and posts.
     *
     * <p>Always returns {@code 200} with the request's real status: {@code POSTED} when the ledger
     * wrote, {@code FAILED} when it refused, {@code POSTING} when it did not answer. The last case
     * is not the user's fault, so it carries no error code — the request is still there to retry.
     */
    @PostMapping("/{disbursementId}/approve")
    public DisbursementResponse approve(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable String disbursementId,
            @RequestBody(required = false) ApproveRequest request) {

        String comment = request == null ? null : request.comment();
        return mapper.toResponse(approvalService.approve(disbursementId, userId, comment));
    }

    @PostMapping("/{disbursementId}/reject")
    public DisbursementResponse reject(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable String disbursementId,
            @Valid @RequestBody ReasonRequest request) {

        return mapper.toResponse(approvalService.reject(disbursementId, userId, request.reason()));
    }

    /** Retries a request stuck in {@code POSTING}, reusing the same idempotency key. */
    @PostMapping("/{disbursementId}/retry")
    public DisbursementResponse retry(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable String disbursementId) {

        return mapper.toResponse(approvalService.retry(disbursementId, userId));
    }

    @PostMapping("/{disbursementId}/reverse")
    public DisbursementResponse reverse(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable String disbursementId,
            @Valid @RequestBody ReasonRequest request) {

        return mapper.toResponse(approvalService.reverse(disbursementId, userId, request.reason()));
    }
}
