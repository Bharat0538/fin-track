package com.fintrack.split.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.split.dto.ExpenseShareResponse;
import com.fintrack.split.dto.SplitExpenseRequest;
import com.fintrack.split.dto.SplitExpenseResponse;
import com.fintrack.split.entity.ExpenseShare;
import com.fintrack.split.entity.GroupMember;
import com.fintrack.split.entity.SplitExpense;
import com.fintrack.split.repository.ExpenseShareRepository;
import com.fintrack.split.repository.GroupMemberRepository;
import com.fintrack.split.repository.SplitExpenseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SplitExpenseService {

    private final SplitExpenseRepository splitExpenseRepository;
    private final ExpenseShareRepository expenseShareRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final GroupService groupService;

    @Transactional
    public SplitExpenseResponse createSplitExpense(String userId, String groupId, SplitExpenseRequest request) {
        groupService.validateMembership(groupId, userId);

        SplitExpense expense = SplitExpense.builder()
                .groupId(groupId)
                .paidBy(userId)
                .amount(request.getAmount())
                .description(request.getDescription())
                .expenseDate(request.getExpenseDate())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .splitType(request.getSplitType())
                .receiptUrl(request.getReceiptUrl())
                .build();

        SplitExpense savedExpense = splitExpenseRepository.save(expense);

        // Calculate and save shares
        if ("EQUAL".equals(request.getSplitType())) {
            List<String> targetUsers = request.getSplitWith();
            if (targetUsers == null || targetUsers.isEmpty()) {
                // If not specified, split with all active members of the group
                targetUsers = groupMemberRepository.findByIdGroupId(groupId).stream()
                        .filter(GroupMember::getIsActive)
                        .map(m -> m.getId().getUserId())
                        .collect(Collectors.toList());
            }

            if (targetUsers.isEmpty()) {
                throw new BusinessException("INVALID_SPLIT", "No users to split the expense with");
            }

            BigDecimal shareAmount = request.getAmount().divide(new BigDecimal(targetUsers.size()), 2, RoundingMode.HALF_UP);
            
            for (String targetUserId : targetUsers) {
                // The payer doesn't "owe" themselves in the debt tracking system if we consider net balances,
                // but for bookkeeping, we can record all shares or skip the payer.
                // Here we'll record the shares for others to track who owes what.
                if (targetUserId.equals(userId)) continue; 

                ExpenseShare share = ExpenseShare.builder()
                        .expenseId(savedExpense.getId())
                        .userId(targetUserId)
                        .amountOwed(shareAmount)
                        .isSettled(false)
                        .build();
                expenseShareRepository.save(share);
            }
        } else {
             // Future enhancement: Custom splits
             throw new BusinessException("NOT_IMPLEMENTED", "Custom splits are not yet supported");
        }

        return mapToResponse(savedExpense);
    }

    public List<SplitExpenseResponse> getGroupExpenses(String groupId, String userId) {
        groupService.validateMembership(groupId, userId);
        return splitExpenseRepository.findByGroupId(groupId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private SplitExpenseResponse mapToResponse(SplitExpense expense) {
        List<ExpenseShareResponse> shares = expenseShareRepository.findByExpenseId(expense.getId()).stream()
                .map(s -> ExpenseShareResponse.builder()
                        .id(s.getId())
                        .userId(s.getUserId())
                        .amountOwed(s.getAmountOwed())
                        .isSettled(s.getIsSettled())
                        .settledAt(s.getSettledAt())
                        .build())
                .collect(Collectors.toList());

        return SplitExpenseResponse.builder()
                .id(expense.getId())
                .groupId(expense.getGroupId())
                .paidBy(expense.getPaidBy())
                .amount(expense.getAmount())
                .currency(expense.getCurrency())
                .description(expense.getDescription())
                .expenseDate(expense.getExpenseDate())
                .splitType(expense.getSplitType())
                .receiptUrl(expense.getReceiptUrl())
                .createdAt(expense.getCreatedAt())
                .shares(shares)
                .build();
    }
}
