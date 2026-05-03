package com.fintrack.budget.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintrack.budget.dto.ActualAmountUpdateRequest;
import com.fintrack.budget.dto.BudgetLineItemResponse;
import com.fintrack.budget.dto.BudgetSnapshotResponse;
import com.fintrack.budget.entity.Budget;
import com.fintrack.budget.entity.BudgetLineItem;
import com.fintrack.budget.entity.BudgetSnapshot;
import com.fintrack.budget.repository.BudgetLineItemRepository;
import com.fintrack.budget.repository.BudgetRepository;
import com.fintrack.budget.repository.BudgetSnapshotRepository;
import com.fintrack.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BudgetTrackingService {

    private final BudgetRepository budgetRepository;
    private final BudgetLineItemRepository lineItemRepository;
    private final BudgetSnapshotRepository snapshotRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public BudgetLineItemResponse updateActualAmount(String budgetId, String userId, String orgId, String category, ActualAmountUpdateRequest request) {
        verifyBudgetAccess(budgetId, userId, orgId);

        BudgetLineItem lineItem = lineItemRepository.findByBudgetIdAndCategory(budgetId, category)
                .orElseThrow(() -> new BusinessException("CATEGORY_NOT_FOUND", "Line item not found for category: " + category));

        lineItem.setActualAmount(request.getActualAmount());

        BudgetLineItem saved = lineItemRepository.save(lineItem);

        // Check if exceeded threshold
        if (saved.getActualAmount().compareTo(BigDecimal.ZERO) > 0 && saved.getPlannedAmount().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal actualPct = saved.getActualAmount()
                    .divide(saved.getPlannedAmount(), 4, java.math.RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"));
            if (actualPct.compareTo(saved.getAlertThresholdPct()) >= 0) {
                log.warn("Budget alert: Category {} has reached {}% of planned amount", category, actualPct);
                // Here we would publish an event to NotificationService
            }
        }

        // Must flush here so DB generated columns (variance, variancePct) update
        lineItemRepository.flush();

        // Refresh from DB to get the generated fields populated
        // Workaround since hibernate @Generated creates a fresh SELECT that we need to trigger manually or let JPA do it via refresh
        // For simplicity, map values manually if they are null but typically Hibernate 6.4 will auto-fetch if setup correctly
        // We will fetch it again completely
        BudgetLineItem refreshed = lineItemRepository.findById(saved.getId()).orElse(saved);

        return BudgetLineItemResponse.builder()
                .id(refreshed.getId())
                .category(refreshed.getCategory())
                .plannedAmount(refreshed.getPlannedAmount())
                .actualAmount(refreshed.getActualAmount())
                .variance(refreshed.getVariance())
                .variancePct(refreshed.getVariancePct())
                .alertThresholdPct(refreshed.getAlertThresholdPct())
                .notes(refreshed.getNotes())
                .build();
    }

    @Transactional
    public BudgetSnapshotResponse takeSnapshot(String budgetId, String userId, String orgId) {
        Budget budget = verifyBudgetAccess(budgetId, userId, orgId);
        LocalDate today = LocalDate.now();

        if (snapshotRepository.findByBudgetIdAndSnapshotDate(budgetId, today).isPresent()) {
            throw new BusinessException("SNAPSHOT_EXISTS", "A snapshot for today already exists");
        }

        List<BudgetLineItem> items = lineItemRepository.findByBudgetId(budgetId);

        BigDecimal totalSpent = items.stream()
                .map(BudgetLineItem::getActualAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, BigDecimal> byCategoryMap = new HashMap<>();
        for (BudgetLineItem item : items) {
            byCategoryMap.put(item.getCategory(), item.getActualAmount());
        }

        String byCategoryJson;
        try {
            byCategoryJson = objectMapper.writeValueAsString(byCategoryMap);
        } catch (JsonProcessingException e) {
            throw new BusinessException("INTERNAL_ERROR", "Failed to serialize snapshot categories");
        }

        BudgetSnapshot snapshot = BudgetSnapshot.builder()
                .budget(budget)
                .snapshotDate(today)
                .totalSpent(totalSpent)
                .byCategory(byCategoryJson)
                .build();

        snapshot = snapshotRepository.save(snapshot);

        return BudgetSnapshotResponse.builder()
                .id(snapshot.getId())
                .budgetId(budgetId)
                .snapshotDate(snapshot.getSnapshotDate())
                .totalSpent(snapshot.getTotalSpent())
                .byCategory(snapshot.getByCategory())
                .createdAt(snapshot.getCreatedAt())
                .build();
    }

    public List<BudgetSnapshotResponse> getSnapshots(String budgetId, String userId, String orgId) {
        verifyBudgetAccess(budgetId, userId, orgId);
        return snapshotRepository.findByBudgetIdOrderBySnapshotDateDesc(budgetId).stream()
                .map(s -> BudgetSnapshotResponse.builder()
                        .id(s.getId())
                        .budgetId(s.getBudget().getId())
                        .snapshotDate(s.getSnapshotDate())
                        .totalSpent(s.getTotalSpent())
                        .byCategory(s.getByCategory())
                        .createdAt(s.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    private Budget verifyBudgetAccess(String budgetId, String userId, String orgId) {
        return budgetRepository.findByIdAndUserIdAndOrgId(budgetId, userId, orgId)
                .orElseThrow(() -> new BusinessException("BUDGET_NOT_FOUND", "Budget not found or access denied"));
    }
}
