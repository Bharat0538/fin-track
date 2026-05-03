package com.fintrack.budget.service;

import com.fintrack.budget.dto.BudgetLineItemRequest;
import com.fintrack.budget.dto.BudgetLineItemResponse;
import com.fintrack.budget.dto.BudgetRequest;
import com.fintrack.budget.dto.BudgetResponse;
import com.fintrack.budget.entity.Budget;
import com.fintrack.budget.entity.BudgetLineItem;
import com.fintrack.budget.repository.BudgetLineItemRepository;
import com.fintrack.budget.repository.BudgetRepository;
import com.fintrack.budget.repository.DepartmentRepository;
import com.fintrack.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final BudgetLineItemRepository lineItemRepository;
    private final DepartmentRepository departmentRepository;

    @Transactional
    public BudgetResponse createBudget(String userId, String orgId, BudgetRequest request) {
        if (budgetRepository.existsByNameAndUserIdAndOrgId(request.getName(), userId, orgId)) {
            throw new BusinessException("BUDGET_EXISTS", "A budget with this name already exists");
        }

        // Validate that sum of line items <= total amount
        BigDecimal sumItems = request.getLineItems().stream()
                .map(BudgetLineItemRequest::getPlannedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (sumItems.compareTo(request.getTotalAmount()) > 0) {
            throw new BusinessException("INVALID_BUDGET", "Sum of planned line items exceeds total budget amount");
        }

        if (request.getDepartmentId() != null && !request.getDepartmentId().isBlank()) {
            if (orgId == null || orgId.isBlank()) {
                throw new BusinessException("INVALID_BUDGET", "Department budgets can only be created by organization users");
            }
            if (!departmentRepository.existsByIdAndOrgId(request.getDepartmentId(), orgId)) {
                throw new BusinessException("DEPARTMENT_NOT_FOUND", "Department not found or belongs to another organization");
            }
        }

        Budget budget = Budget.builder()
                .userId(userId)
                .orgId(orgId)
                .departmentId(request.getDepartmentId())
                .name(request.getName())
                .periodType(request.getPeriodType())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .totalAmount(request.getTotalAmount())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .build();

        final Budget savedBudget = budgetRepository.save(budget);

        List<BudgetLineItem> lineItems = request.getLineItems().stream()
                .map(itemReq -> BudgetLineItem.builder()
                        .budget(savedBudget)
                        .categoryId(itemReq.getCategoryId())
                        .category(itemReq.getCategory())
                        .plannedAmount(itemReq.getPlannedAmount())
                        .alertThresholdPct(itemReq.getAlertThresholdPct() != null ? itemReq.getAlertThresholdPct() : new BigDecimal("80.0"))
                        .notes(itemReq.getNotes())
                        .build())
                .collect(Collectors.toList());

        List<BudgetLineItem> savedLineItems = lineItemRepository.saveAll(lineItems);
        return mapToResponse(savedBudget, savedLineItems);
    }

    public Page<BudgetResponse> getBudgets(String userId, String orgId, Pageable pageable) {
        return budgetRepository.findByUserIdAndOrgId(userId, orgId, pageable)
                .map(budget -> {
                    List<BudgetLineItem> items = lineItemRepository.findByBudgetId(budget.getId());
                    return mapToResponse(budget, items);
                });
    }

    public BudgetResponse getBudgetById(String id, String userId, String orgId) {
        Budget budget = budgetRepository.findByIdAndUserIdAndOrgId(id, userId, orgId)
                .orElseThrow(() -> new BusinessException("BUDGET_NOT_FOUND", "Budget not found"));
        List<BudgetLineItem> items = lineItemRepository.findByBudgetId(budget.getId());
        return mapToResponse(budget, items);
    }

    @Transactional
    public BudgetResponse updateBudget(String id, String userId, String orgId, BudgetRequest request) {
        Budget budget = budgetRepository.findByIdAndUserIdAndOrgId(id, userId, orgId)
                .orElseThrow(() -> new BusinessException("BUDGET_NOT_FOUND", "Budget not found"));

        BigDecimal sumItems = request.getLineItems().stream()
                .map(BudgetLineItemRequest::getPlannedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (sumItems.compareTo(request.getTotalAmount()) > 0) {
            throw new BusinessException("INVALID_BUDGET", "Sum of planned line items exceeds total budget amount");
        }
        
        if (request.getDepartmentId() != null && !request.getDepartmentId().isBlank()) {
            if (orgId == null || orgId.isBlank()) {
                throw new BusinessException("INVALID_BUDGET", "Department budgets can only be updated by organization users");
            }
            if (!departmentRepository.existsByIdAndOrgId(request.getDepartmentId(), orgId)) {
                throw new BusinessException("DEPARTMENT_NOT_FOUND", "Department not found or belongs to another organization");
            }
            budget.setDepartmentId(request.getDepartmentId());
        } else {
            budget.setDepartmentId(null);
        }

        budget.setName(request.getName());
        budget.setPeriodType(request.getPeriodType());
        budget.setStartDate(request.getStartDate());
        budget.setEndDate(request.getEndDate());
        budget.setTotalAmount(request.getTotalAmount());
        if (request.getCurrency() != null) {
            budget.setCurrency(request.getCurrency());
        }

        Budget savedBudget = budgetRepository.save(budget);

        // For simplicity, handle line items by deleting old and inserting new vs merging
        // In a real app we might merge them to retain actual_amount per category
        // But let's assume update budget means updating plan + mapping actuals by category name
        List<BudgetLineItem> existingItems = lineItemRepository.findByBudgetId(id);

        lineItemRepository.deleteByBudgetId(id);

        List<BudgetLineItem> newLineItems = request.getLineItems().stream()
                .map(req -> {
                    // Try to preserve actual_amount if category already existed
                    BigDecimal existingActual = existingItems.stream()
                            .filter(ei -> ei.getCategory().equals(req.getCategory()))
                            .map(BudgetLineItem::getActualAmount)
                            .findFirst()
                            .orElse(BigDecimal.ZERO);

                    return BudgetLineItem.builder()
                            .budget(savedBudget)
                            .categoryId(req.getCategoryId())
                            .category(req.getCategory())
                            .plannedAmount(req.getPlannedAmount())
                            .actualAmount(existingActual)
                            .alertThresholdPct(req.getAlertThresholdPct() != null ? req.getAlertThresholdPct() : new BigDecimal("80.0"))
                            .notes(req.getNotes())
                            .build();
                })
                .collect(Collectors.toList());

        List<BudgetLineItem> savedLineItems = lineItemRepository.saveAll(newLineItems);
        return mapToResponse(savedBudget, savedLineItems);
    }

    @Transactional
    public void deleteBudget(String id, String userId, String orgId) {
        Budget budget = budgetRepository.findByIdAndUserIdAndOrgId(id, userId, orgId)
                .orElseThrow(() -> new BusinessException("BUDGET_NOT_FOUND", "Budget not found"));
        // Cascades delete to line items due to DB constraint (ON DELETE CASCADE)
        // But we should delete via repository to be safe
        lineItemRepository.deleteByBudgetId(id);
        budgetRepository.delete(budget);
    }

    private BudgetResponse mapToResponse(Budget budget, List<BudgetLineItem> items) {
        BigDecimal totalActual = items.stream()
                .map(BudgetLineItem::getActualAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return BudgetResponse.builder()
                .id(budget.getId())
                .orgId(budget.getOrgId())
                .userId(budget.getUserId())
                .departmentId(budget.getDepartmentId())
                .name(budget.getName())
                .periodType(budget.getPeriodType())
                .startDate(budget.getStartDate())
                .endDate(budget.getEndDate())
                .totalAmount(budget.getTotalAmount())
                .totalActualAmount(totalActual)
                .currency(budget.getCurrency())
                .status(budget.getStatus())
                .createdAt(budget.getCreatedAt())
                .lineItems(items.stream()
                        .map(i -> BudgetLineItemResponse.builder()
                                .id(i.getId())
                                .categoryId(i.getCategoryId())
                                .category(i.getCategory())
                                .plannedAmount(i.getPlannedAmount())
                                .actualAmount(i.getActualAmount())
                                .variance(i.getVariance())
                                .variancePct(i.getVariancePct())
                                .alertThresholdPct(i.getAlertThresholdPct())
                                .notes(i.getNotes())
                                .build())
                        .collect(Collectors.toList()))
                .build();
    }
}
