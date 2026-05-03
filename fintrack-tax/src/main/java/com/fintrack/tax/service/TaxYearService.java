package com.fintrack.tax.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.tax.dto.TaxYearRequest;
import com.fintrack.tax.dto.TaxYearResponse;
import com.fintrack.tax.entity.TaxYear;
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
public class TaxYearService {

    private final TaxYearRepository taxYearRepository;

    @Transactional
    public TaxYearResponse createTaxYear(String userId, TaxYearRequest request) {
        if (taxYearRepository.findByUserIdAndYear(userId, request.getYear()).isPresent()) {
            throw new BusinessException("TAX_YEAR_ALREADY_EXISTS", "Tax year " + request.getYear() + " already exists for this user");
        }

        TaxYear taxYear = TaxYear.builder()
                .userId(userId)
                .year(request.getYear())
                .country(request.getCountry() != null ? request.getCountry() : "US")
                .filingStatus(request.getFilingStatus())
                .notes(request.getNotes())
                .status("IN_PROGRESS")
                .build();

        TaxYear saved = taxYearRepository.save(taxYear);
        return mapToResponse(saved);
    }

    public List<TaxYearResponse> getUserTaxYears(String userId) {
        return taxYearRepository.findByUserId(userId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public TaxYearResponse getTaxYearById(String taxYearId, String userId) {
        TaxYear taxYear = taxYearRepository.findById(taxYearId)
                .orElseThrow(() -> new BusinessException("TAX_YEAR_NOT_FOUND", "Tax year not found"));
        
        if (!taxYear.getUserId().equals(userId)) {
            throw new BusinessException("UNAUTHORIZED_ACCESS", "You do not have access to this tax year");
        }

        return mapToResponse(taxYear);
    }

    @Transactional
    public TaxYearResponse updateTaxYearStatus(String taxYearId, String userId, String status) {
        TaxYear taxYear = taxYearRepository.findById(taxYearId)
                .orElseThrow(() -> new BusinessException("TAX_YEAR_NOT_FOUND", "Tax year not found"));

        if (!taxYear.getUserId().equals(userId)) {
            throw new BusinessException("UNAUTHORIZED_ACCESS", "You do not have access to this tax year");
        }

        taxYear.setStatus(status);
        TaxYear updated = taxYearRepository.save(taxYear);
        return mapToResponse(updated);
    }

    private TaxYearResponse mapToResponse(TaxYear taxYear) {
        return TaxYearResponse.builder()
                .id(taxYear.getId())
                .userId(taxYear.getUserId())
                .orgId(taxYear.getOrgId())
                .year(taxYear.getYear())
                .country(taxYear.getCountry())
                .filingStatus(taxYear.getFilingStatus())
                .status(taxYear.getStatus())
                .notes(taxYear.getNotes())
                .createdAt(taxYear.getCreatedAt())
                .build();
    }
}
