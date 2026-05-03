package com.fintrack.savings.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.savings.dto.SavingsGoalRequest;
import com.fintrack.savings.dto.SavingsGoalResponse;
import com.fintrack.savings.entity.SavingsGoal;
import com.fintrack.savings.repository.SavingsGoalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Slf4j
public class SavingsGoalService {

    private final SavingsGoalRepository savingsGoalRepository;

    @Transactional
    public SavingsGoalResponse createGoal(String userId, SavingsGoalRequest request) {
        SavingsGoal goal = SavingsGoal.builder()
                .userId(userId)
                .name(request.getName())
                .description(request.getDescription())
                .targetAmount(request.getTargetAmount())
                .currentAmount(BigDecimal.ZERO)
                .targetDate(request.getTargetDate())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .status("ACTIVE")
                .icon(request.getIcon())
                .color(request.getColor())
                .monthlyTarget(request.getMonthlyTarget())
                .build();

        SavingsGoal saved = savingsGoalRepository.save(goal);
        return mapToResponse(saved);
    }

    public Page<SavingsGoalResponse> getGoals(String userId, Pageable pageable) {
        return savingsGoalRepository.findByUserId(userId, pageable)
                .map(this::mapToResponse);
    }

    public SavingsGoalResponse getGoalById(String id, String userId) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("GOAL_NOT_FOUND", "Savings goal not found"));
        return mapToResponse(goal);
    }

    @Transactional
    public SavingsGoalResponse updateGoal(String id, String userId, SavingsGoalRequest request) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("GOAL_NOT_FOUND", "Savings goal not found"));

        goal.setName(request.getName());
        goal.setDescription(request.getDescription());
        goal.setTargetAmount(request.getTargetAmount());
        goal.setTargetDate(request.getTargetDate());
        
        if (request.getCurrency() != null) {
            goal.setCurrency(request.getCurrency());
        }
        if (request.getIcon() != null) {
            goal.setIcon(request.getIcon());
        }
        if (request.getColor() != null) {
            goal.setColor(request.getColor());
        }
        if (request.getMonthlyTarget() != null) {
            goal.setMonthlyTarget(request.getMonthlyTarget());
        }
        
        // Check if reached based on target change and current amount
        if (goal.getCurrentAmount().compareTo(goal.getTargetAmount()) >= 0) {
            goal.setStatus("REACHED");
        } else if ("REACHED".equals(goal.getStatus())) {
            // Revert back to active if target is increased
            goal.setStatus("ACTIVE");
        }

        SavingsGoal saved = savingsGoalRepository.save(goal);
        return mapToResponse(saved);
    }

    @Transactional
    public SavingsGoalResponse updateStatus(String id, String userId, String status) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("GOAL_NOT_FOUND", "Savings goal not found"));
        
        if (!status.equals("ACTIVE") && !status.equals("PAUSED") && !status.equals("REACHED")) {
            throw new BusinessException("INVALID_STATUS", "Status must be ACTIVE, PAUSED, or REACHED");
        }

        goal.setStatus(status);
        SavingsGoal saved = savingsGoalRepository.save(goal);
        return mapToResponse(saved);
    }

    @Transactional
    public void deleteGoal(String id, String userId) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("GOAL_NOT_FOUND", "Savings goal not found"));
        
        savingsGoalRepository.delete(goal);
    }

    private SavingsGoalResponse mapToResponse(SavingsGoal goal) {
        return SavingsGoalResponse.builder()
                .id(goal.getId())
                .userId(goal.getUserId())
                .name(goal.getName())
                .description(goal.getDescription())
                .targetAmount(goal.getTargetAmount())
                .currentAmount(goal.getCurrentAmount())
                .targetDate(goal.getTargetDate())
                .currency(goal.getCurrency())
                .status(goal.getStatus())
                .icon(goal.getIcon())
                .color(goal.getColor())
                .monthlyTarget(goal.getMonthlyTarget())
                .createdAt(goal.getCreatedAt())
                .updatedAt(goal.getUpdatedAt())
                .build();
    }
}
