package com.example.disbursement.api;

import com.example.disbursement.api.dto.ContractResponse;
import com.example.disbursement.application.DisbursementService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Contracts are read-only seed data: this system neither creates nor approves them. */
@RestController
@RequestMapping("/api/v1/contracts")
public class ContractController {

    private final DisbursementService disbursementService;
    private final DisbursementMapper mapper;

    public ContractController(DisbursementService disbursementService, DisbursementMapper mapper) {
        this.disbursementService = disbursementService;
        this.mapper = mapper;
    }

    @GetMapping
    public List<ContractResponse> list() {
        return disbursementService.contracts().stream()
                .map(mapper::toResponse)
                .toList();
    }
}
