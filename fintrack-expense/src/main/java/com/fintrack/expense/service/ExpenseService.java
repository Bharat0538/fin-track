package com.fintrack.expense.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.expense.dto.ExpenseRequest;
import com.fintrack.expense.dto.ExpenseResponse;
import com.fintrack.expense.entity.Expense;
import com.fintrack.expense.entity.ExpenseAuditLog;
import com.fintrack.expense.entity.ExpensePolicy;
import com.fintrack.expense.event.ExpenseSubmittedEvent;
import com.fintrack.expense.repository.ExpenseAuditLogRepository;
import com.fintrack.expense.repository.ExpensePolicyRepository;
import com.fintrack.expense.repository.ExpenseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final ExpensePolicyRepository policyRepository;
    private final ExpenseAuditLogRepository auditLogRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final ApprovalWorkflowService approvalWorkflowService;

    @Transactional
    public ExpenseResponse submitExpense(String orgId, String userId, ExpenseRequest request) {
        // 1. Fetch or create a default active policy for org
        ExpensePolicy policy = policyRepository.findByOrgIdAndIsActiveTrue(orgId)
                .orElseGet(() -> {
                    ExpensePolicy defaultPolicy = ExpensePolicy.builder()
                            .orgId(orgId)
                            .name("Default Policy")
                            .maxAmount(new java.math.BigDecimal("10000.00"))
                            .requiresReceiptAbove(new java.math.BigDecimal("25.00"))
                            .autoApproveBelow(new java.math.BigDecimal("100.00"))
                            .isActive(true)
                            .build();
                    return policyRepository.save(defaultPolicy);
                });

        // 2. Validate against policy (naive validation for demo purposes)
        if (policy.getMaxAmount() != null && request.getAmount().compareTo(policy.getMaxAmount()) > 0) {
            throw new BusinessException("AMOUNT_EXCEEDS_POLICY", "Expense amount exceeds policy maximum: " + policy.getMaxAmount());
        }

        if (policy.getRequiresReceiptAbove() != null 
                && request.getAmount().compareTo(policy.getRequiresReceiptAbove()) > 0 
                && (request.getReceiptUrl() == null || request.getReceiptUrl().isEmpty())) {
            throw new BusinessException("RECEIPT_REQUIRED", "Receipt is required for expenses above " + policy.getRequiresReceiptAbove());
        }

        // 3. Determine Initial Status
        String initialStatus = "SUBMITTED";
        if (policy.getAutoApproveBelow() != null && request.getAmount().compareTo(policy.getAutoApproveBelow()) <= 0) {
            initialStatus = "APPROVED"; // Auto-approve
        } else {
            initialStatus = "PENDING_APPROVAL";
        }

        // 4. Create and Save Expense
        Expense expense = Expense.builder()
                .orgId(orgId)
                .userId(userId)
                .policy(policy)
                .amount(request.getAmount())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .category(request.getCategory())
                .subCategory(request.getSubCategory())
                .merchant(request.getMerchant())
                .description(request.getDescription())
                .expenseDate(request.getExpenseDate())
                .receiptUrl(request.getReceiptUrl())
                .status(initialStatus)
                .reimbursable(request.getReimbursable() != null ? request.getReimbursable() : true)
                .projectCode(request.getProjectCode())
                .costCenter(request.getCostCenter())
                .tags(tagsToJson(request.getTags()))
                .build();

        expense = expenseRepository.save(expense);

        if ("APPROVED".equals(initialStatus)) {
            eventPublisher.publishEvent(new com.fintrack.expense.event.ExpenseApprovedEvent(this, expense));
        }

        // 5. Generate Approval Request if needed
        if ("PENDING_APPROVAL".equals(initialStatus)) {
            approvalWorkflowService.createApprovalRequest(expense, userId);
        }

        // 6. Audit Log
        ExpenseAuditLog auditLog = ExpenseAuditLog.builder()
                .expenseId(expense.getId())
                .actorId(userId)
                .action("SUBMITTED")
                .build();
        auditLogRepository.save(auditLog);

        // 7. Publish Event (e.g., for notifications)
        eventPublisher.publishEvent(new ExpenseSubmittedEvent(this, expense));

        return mapToResponse(expense);
    }

    public Page<ExpenseResponse> getExpensesForUser(String userId, Pageable pageable) {
        return expenseRepository.findByUserId(userId, pageable)
                .map(this::mapToResponse);
    }

    public ExpenseResponse getExpenseById(String expenseId, String userId) {
        Expense expense = expenseRepository.findByIdAndUserId(expenseId, userId)
                .orElseThrow(() -> new BusinessException("EXPENSE_NOT_FOUND", "Expense not found or unauthorized"));
        return mapToResponse(expense);
    }

    private ExpenseResponse mapToResponse(Expense expense) {
        return ExpenseResponse.builder()
                .id(expense.getId())
                .orgId(expense.getOrgId())
                .userId(expense.getUserId())
                .policyId(expense.getPolicy() != null ? expense.getPolicy().getId() : null)
                .amount(expense.getAmount())
                .currency(expense.getCurrency())
                .category(expense.getCategory())
                .subCategory(expense.getSubCategory())
                .merchant(expense.getMerchant())
                .description(expense.getDescription())
                .expenseDate(expense.getExpenseDate())
                .receiptUrl(expense.getReceiptUrl())
                .status(expense.getStatus())
                .reimbursable(expense.getReimbursable())
                .projectCode(expense.getProjectCode())
                .costCenter(expense.getCostCenter())
                .tags(tagsFromJson(expense.getTags()))
                .createdAt(expense.getCreatedAt())
                .updatedAt(expense.getUpdatedAt())
                .build();
    }

    private String tagsToJson(List<String> tags) {
        if (tags == null || tags.isEmpty()) return "[]";
        try {
            return new ObjectMapper().writeValueAsString(tags);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> tagsFromJson(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return new ObjectMapper().readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
