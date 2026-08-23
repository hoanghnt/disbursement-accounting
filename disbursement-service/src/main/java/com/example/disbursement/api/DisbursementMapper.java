package com.example.disbursement.api;

import com.example.disbursement.api.dto.ContractResponse;
import com.example.disbursement.api.dto.CreateDisbursementRequest;
import com.example.disbursement.api.dto.DisbursementResponse;
import com.example.disbursement.api.dto.PreviewLineResponse;
import com.example.disbursement.api.dto.PreviewResponse;
import com.example.disbursement.application.LedgerEntry;
import com.example.disbursement.domain.exception.InvalidAmountException;
import com.example.disbursement.domain.model.DisbursementRequest;
import com.example.disbursement.domain.model.LoanContract;
import com.example.disbursement.domain.model.Money;
import com.example.disbursement.domain.model.NewDisbursementCommand;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

/** Translates between API contract DTOs and domain models. */
@Component
public class DisbursementMapper {

    public NewDisbursementCommand toCommand(CreateDisbursementRequest request, String createdBy) {
        return new NewDisbursementCommand(
                request.contractNo(),
                toMoney(request.amount()),
                request.customerAccountNo(),
                request.valueDate(),
                request.note(),
                createdBy);
    }

    /**
     * Parses an amount string into {@link Money}.
     *
     * <p>Format only. Whether the amount is positive and within the limit are business rules and
     * belong to the domain validator (BR-04, BR-05).
     */
    private Money toMoney(String rawAmount) {
        try {
            return new Money(new BigDecimal(rawAmount), Money.VND);
        } catch (NumberFormatException e) {
            throw new InvalidAmountException("Malformed amount: " + rawAmount);
        }
    }

    public ContractResponse toResponse(LoanContract contract) {
        return new ContractResponse(
                contract.contractNo(),
                contract.customerName(),
                contract.customerAccountNo(),
                contract.limitAmount().toPlainString(),
                contract.status(),
                contract.isDisbursed());
    }

    public DisbursementResponse toResponse(DisbursementRequest request) {
        return toResponse(request, null);
    }

    public DisbursementResponse toResponse(DisbursementRequest request, LedgerEntry preview) {
        return new DisbursementResponse(
                request.disbursementId(),
                request.contractNo(),
                request.customerName(),
                request.customerAccountNo(),
                request.amount().toPlainString(),
                request.valueDate(),
                request.status(),
                request.note(),
                request.createdBy(),
                request.createdAt(),
                request.approvedBy(),
                request.approvedAt(),
                request.journalEntryId(),
                request.errorCode(),
                toPreview(preview));
    }

    private PreviewResponse toPreview(LedgerEntry preview) {
        if (preview == null) {
            return null;
        }
        List<PreviewLineResponse> lines = preview.lines().stream()
                .map(line -> new PreviewLineResponse(line.lineNo(), line.side(),
                        line.accountNo(), line.accountName(), line.amount()))
                .toList();

        return new PreviewResponse(lines, preview.totalDebit(), preview.totalCredit());
    }
}
