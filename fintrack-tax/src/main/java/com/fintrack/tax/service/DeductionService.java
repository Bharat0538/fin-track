package com.fintrack.tax.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.tax.dto.DeductionRequest;
import com.fintrack.tax.dto.DeductionResponse;
import com.fintrack.tax.entity.Deduction;
import com.fintrack.tax.entity.TaxYear;
import com.fintrack.tax.repository.DeductionRepository;
import com.fintrack.tax.repository.TaxYearRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeductionService {

    private final DeductionRepository deductionRepository;
    private final TaxYearRepository taxYearRepository;

    @Transactional
    public DeductionResponse addDeduction(String userId, String taxYearId, DeductionRequest request) {
        validateTaxYearAccess(taxYearId, userId);

        Deduction deduction = Deduction.builder()
                .taxYearId(taxYearId)
                .userId(userId)
                .category(request.getCategory())
                .subCategory(request.getSubCategory())
                .amount(request.getAmount())
                .description(request.getDescription())
                .documentUrl(request.getDocumentUrl())
                .deductionDate(request.getDeductionDate())
                .sourceTxnId(request.getSourceTxnId())
                .isVerified(false)
                .build();

        Deduction saved = deductionRepository.save(deduction);
        return mapToResponse(saved);
    }

    public List<DeductionResponse> getTaxYearDeductions(String userId, String taxYearId) {
        validateTaxYearAccess(taxYearId, userId);
        return deductionRepository.findByTaxYearId(taxYearId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public DeductionResponse verifyDeduction(String userId, String deductionId, Boolean isVerified) {
        Deduction deduction = deductionRepository.findById(deductionId)
                .orElseThrow(() -> new BusinessException("DEDUCTION_NOT_FOUND", "Deduction not found"));

        if (!deduction.getUserId().equals(userId)) {
            throw new BusinessException("UNAUTHORIZED_ACCESS", "You do not have access to this deduction");
        }

        deduction.setIsVerified(isVerified);
        Deduction updated = deductionRepository.save(deduction);
        return mapToResponse(updated);
    }

    @Transactional
    public void deleteDeduction(String userId, String deductionId) {
        Deduction deduction = deductionRepository.findById(deductionId)
                .orElseThrow(() -> new BusinessException("DEDUCTION_NOT_FOUND", "Deduction not found"));

        if (!deduction.getUserId().equals(userId)) {
            throw new BusinessException("UNAUTHORIZED_ACCESS", "You do not have access to this deduction");
        }

        deductionRepository.delete(deduction);
    }

    private void validateTaxYearAccess(String taxYearId, String userId) {
        TaxYear taxYear = taxYearRepository.findById(taxYearId)
                .orElseThrow(() -> new BusinessException("TAX_YEAR_NOT_FOUND", "Tax year not found"));
        
        if (!taxYear.getUserId().equals(userId)) {
            throw new BusinessException("UNAUTHORIZED_ACCESS", "You do not have access to this tax year");
        }
    }

    private DeductionResponse mapToResponse(Deduction deduction) {
        return DeductionResponse.builder()
                .id(deduction.getId())
                .taxYearId(deduction.getTaxYearId())
                .userId(deduction.getUserId())
                .category(deduction.getCategory())
                .subCategory(deduction.getSubCategory())
                .amount(deduction.getAmount())
                .description(deduction.getDescription())
                .documentUrl(deduction.getDocumentUrl())
                .deductionDate(deduction.getDeductionDate())
                .isVerified(deduction.getIsVerified())
                .sourceTxnId(deduction.getSourceTxnId())
                .createdAt(deduction.getCreatedAt())
                .build();
    }
}
