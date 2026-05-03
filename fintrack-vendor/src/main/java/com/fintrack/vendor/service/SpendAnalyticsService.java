package com.fintrack.vendor.service;

import com.fintrack.vendor.repository.VendorSpendRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class SpendAnalyticsService {

    private final VendorSpendRepository spendRepository;

    public List<Object[]> getSpendByVendorAndDateRange(String orgId, LocalDate startDate, LocalDate endDate) {
        return spendRepository.findSpendByVendorAndDateRange(orgId, startDate, endDate);
    }

    public List<Object[]> getMonthlySpendByVendor(String orgId) {
        return spendRepository.findMonthlySpendByVendor(orgId);
    }
}
