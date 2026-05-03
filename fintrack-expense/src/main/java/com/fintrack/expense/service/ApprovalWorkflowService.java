package com.fintrack.expense.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.expense.dto.ApprovalActionRequest;
import com.fintrack.expense.entity.ApprovalRequest;
import com.fintrack.expense.entity.Expense;
import com.fintrack.expense.entity.ExpenseAuditLog;
import com.fintrack.expense.event.ExpenseApprovedEvent;
import com.fintrack.expense.repository.ApprovalRequestRepository;
import com.fintrack.expense.repository.ExpenseAuditLogRepository;
import com.fintrack.expense.repository.ExpenseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ApprovalWorkflowService {

    private final ApprovalRequestRepository approvalRepository;
    private final ExpenseRepository expenseRepository;
    private final ExpenseAuditLogRepository auditLogRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void createApprovalRequest(Expense expense, String submitterId) {
        // In a real app, this would lookup the manager or finance team based on org structure.
        // For simplicity, we just assign a dummy approver UUID (or logic could be added to pick roles).
        String dummyApproverId = "00000000-0000-0000-0000-000000000000";

        ApprovalRequest approvalRequest = ApprovalRequest.builder()
                .expense(expense)
                .approverId(dummyApproverId)
                .submitterId(submitterId)
                .status("PENDING")
                .sequenceOrder(1)
                .build();

        approvalRepository.save(approvalRequest);
        log.info("Created approval request for expense {}", expense.getId());
    }

    @Transactional
    public void processApproval(String expenseId, String approverId, ApprovalActionRequest request) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new BusinessException("EXPENSE_NOT_FOUND", "Expense not found"));

        if (!"PENDING_APPROVAL".equals(expense.getStatus())) {
            throw new BusinessException("INVALID_STATUS", "Expense is not pending approval");
        }

        List<ApprovalRequest> pendingApprovals = approvalRepository.findByExpenseId(expenseId);
        if (pendingApprovals.isEmpty()) {
            throw new BusinessException("NO_PENDING_APPROVALS", "No pending approval requests found for this expense");
        }

        ApprovalRequest activeRequest = pendingApprovals.stream()
                .filter(ar -> "PENDING".equals(ar.getStatus()))
                // In a real app, we would verify ar.getApproverId().equals(approverId) here
                // but we are using a simplified flow.
                .findFirst()
                .orElseThrow(() -> new BusinessException("NO_ACTIVE_REQUEST", "No active approval request found"));

        String action = request.getAction().toUpperCase();
        if (!"APPROVE".equals(action) && !"REJECT".equals(action)) {
            throw new BusinessException("INVALID_ACTION", "Invalid action. Must be APPROVE or REJECT");
        }

        // Update Approval Request
        activeRequest.setStatus(action + "D"); // APPROVED or REJECTED
        activeRequest.setComments(request.getComments());
        activeRequest.setDecidedAt(LocalDateTime.now());
        approvalRepository.save(activeRequest);

        // Update Expense
        String oldStatus = expense.getStatus();
        expense.setStatus(action + "D");
        expense = expenseRepository.save(expense);

        // Audit Log
        ExpenseAuditLog auditLog = ExpenseAuditLog.builder()
                .expenseId(expense.getId())
                .actorId(approverId)
                .action(action + "D")
                .newValues("{\"status\":\"" + expense.getStatus() + "\"}")
                .oldValues("{\"status\":\"" + oldStatus + "\"}")
                .build();
        auditLogRepository.save(auditLog);

        // Publish Event if Approved
        if ("APPROVED".equals(expense.getStatus())) {
            eventPublisher.publishEvent(new ExpenseApprovedEvent(this, expense));
        }

        log.info("Expense {} was {} by {}", expenseId, action, approverId);
    }
}
