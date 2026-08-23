package com.example.disbursement.api.dto;

import java.util.List;

/** Preview entry from the ledger. The approver must see it before money moves. */
public record PreviewResponse(List<PreviewLineResponse> lines, String totalDebit, String totalCredit) {
}
