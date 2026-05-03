package com.fintrack.split.service;

import com.fintrack.split.dto.DebtSummaryResponse;
import com.fintrack.split.dto.SettlementRequest;
import com.fintrack.split.dto.SettlementResponse;
import com.fintrack.split.entity.ExpenseShare;
import com.fintrack.split.entity.GroupMember;
import com.fintrack.split.entity.Settlement;
import com.fintrack.split.entity.SplitExpense;
import com.fintrack.split.repository.ExpenseShareRepository;
import com.fintrack.split.repository.GroupMemberRepository;
import com.fintrack.split.repository.SettlementRepository;
import com.fintrack.split.repository.SplitExpenseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SettlementService {

    private final SettlementRepository settlementRepository;
    private final SplitExpenseRepository splitExpenseRepository;
    private final ExpenseShareRepository expenseShareRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final GroupService groupService;

    @Transactional
    public SettlementResponse createSettlement(String userId, String groupId, SettlementRequest request) {
        groupService.validateMembership(groupId, userId);
        groupService.validateMembership(groupId, request.getToUser());

        Settlement settlement = Settlement.builder()
                .groupId(groupId)
                .fromUser(userId)
                .toUser(request.getToUser())
                .amount(request.getAmount())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .notes(request.getNotes())
                .settledAt(LocalDateTime.now())
                .build();

        Settlement saved = settlementRepository.save(settlement);
        return mapToResponse(saved);
    }

    public DebtSummaryResponse getDebtSummary(String groupId, String userId) {
        groupService.validateMembership(groupId, userId);

        List<GroupMember> members = groupMemberRepository.findByIdGroupId(groupId);
        Map<String, BigDecimal> balances = new HashMap<>();

        // Initialize everyone with zero
        for (GroupMember member : members) {
            if (!member.getId().getUserId().equals(userId)) {
                balances.put(member.getId().getUserId(), BigDecimal.ZERO);
            }
        }

        // 1. Calculate how much others owe you (Expenses paid by you)
        List<SplitExpense> expensesByYou = splitExpenseRepository.findByGroupId(groupId).stream()
                .filter(e -> e.getPaidBy().equals(userId))
                .collect(Collectors.toList());

        for (SplitExpense expense : expensesByYou) {
            List<ExpenseShare> shares = expenseShareRepository.findByExpenseId(expense.getId());
            for (ExpenseShare share : shares) {
                if (balances.containsKey(share.getUserId())) {
                    balances.put(share.getUserId(), balances.get(share.getUserId()).add(share.getAmountOwed()));
                }
            }
        }

        // 2. Calculate how much you owe others (Expenses paid by them where you are a sharer)
        List<SplitExpense> otherExpenses = splitExpenseRepository.findByGroupId(groupId).stream()
                .filter(e -> !e.getPaidBy().equals(userId))
                .collect(Collectors.toList());

        for (SplitExpense expense : otherExpenses) {
            List<ExpenseShare> shares = expenseShareRepository.findByExpenseId(expense.getId());
            for (ExpenseShare share : shares) {
                if (share.getUserId().equals(userId)) {
                    String otherUser = expense.getPaidBy();
                    if (balances.containsKey(otherUser)) {
                        balances.put(otherUser, balances.get(otherUser).subtract(share.getAmountOwed()));
                    } else {
                        balances.put(otherUser, share.getAmountOwed().negate());
                    }
                }
            }
        }

        // 3. Subtract payments you already made (Settlements from you)
        List<Settlement> settlementsFromYou = settlementRepository.findByGroupId(groupId).stream()
                .filter(s -> s.getFromUser().equals(userId))
                .collect(Collectors.toList());
        
        for (Settlement s : settlementsFromYou) {
            if (balances.containsKey(s.getToUser())) {
                // You paid them, so they owe you "more" (effectively cancelling out what you owed them)
                balances.put(s.getToUser(), balances.get(s.getToUser()).add(s.getAmount()));
            }
        }

        // 4. Add payments made to you (Settlements to you)
        List<Settlement> settlementsToYou = settlementRepository.findByGroupId(groupId).stream()
                .filter(s -> s.getToUser().equals(userId))
                .collect(Collectors.toList());
        
        for (Settlement s : settlementsToYou) {
            if (balances.containsKey(s.getFromUser())) {
                // They paid you, so they owe you "less"
                balances.put(s.getFromUser(), balances.get(s.getFromUser()).subtract(s.getAmount()));
            }
        }

        BigDecimal netTotal = balances.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        return DebtSummaryResponse.builder()
                .groupId(groupId)
                .userId(userId)
                .netBalance(netTotal)
                .balances(balances)
                .build();
    }

    private SettlementResponse mapToResponse(Settlement settlement) {
        return SettlementResponse.builder()
                .id(settlement.getId())
                .groupId(settlement.getGroupId())
                .fromUser(settlement.getFromUser())
                .toUser(settlement.getToUser())
                .amount(settlement.getAmount())
                .currency(settlement.getCurrency())
                .notes(settlement.getNotes())
                .settledAt(settlement.getSettledAt())
                .build();
    }
}
