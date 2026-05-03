package com.fintrack.savings.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.savings.dto.ContributionRequest;
import com.fintrack.savings.dto.ContributionResponse;
import com.fintrack.savings.entity.Contribution;
import com.fintrack.savings.entity.SavingsGoal;
import com.fintrack.savings.repository.ContributionRepository;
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
public class ContributionService {

    private final ContributionRepository contributionRepository;
    private final SavingsGoalRepository savingsGoalRepository;

    @Transactional
    public ContributionResponse addContribution(String userId, String goalId, ContributionRequest request) {
        SavingsGoal goal = getGoalWithPermissionCheck(goalId, userId);

        Contribution contribution = Contribution.builder()
                .goalId(goal.getId())
                .amount(request.getAmount())
                .notes(request.getNotes())
                .contributionDate(request.getContributionDate())
                .build();

        Contribution saved = contributionRepository.save(contribution);

        // Update goal current amount
        BigDecimal newAmount = goal.getCurrentAmount().add(request.getAmount());
        goal.setCurrentAmount(newAmount);
        
        // Auto-status update
        if (newAmount.compareTo(goal.getTargetAmount()) >= 0) {
            goal.setStatus("REACHED");
        }

        savingsGoalRepository.save(goal);

        return mapToResponse(saved);
    }

    public Page<ContributionResponse> getContributionsForGoal(String userId, String goalId, Pageable pageable) {
        // Ensure user has access
        getGoalWithPermissionCheck(goalId, userId);

        return contributionRepository.findByGoalIdOrderByContributionDateDesc(goalId, pageable)
                .map(this::mapToResponse);
    }

    @Transactional
    public void removeContribution(String userId, String goalId, String contributionId) {
        SavingsGoal goal = getGoalWithPermissionCheck(goalId, userId);

        Contribution contribution = contributionRepository.findById(contributionId)
                .orElseThrow(() -> new BusinessException("CONTRIBUTION_NOT_FOUND", "Contribution not found"));

        if (!contribution.getGoalId().equals(goal.getId())) {
            throw new BusinessException("INVALID_CONTRIBUTION", "Contribution does not belong to this goal");
        }

        // Revert goal amount
        BigDecimal updatedAmount = goal.getCurrentAmount().subtract(contribution.getAmount());
        goal.setCurrentAmount(updatedAmount);
        
        // Revert status if necessary
        if ("REACHED".equals(goal.getStatus()) && updatedAmount.compareTo(goal.getTargetAmount()) < 0) {
            goal.setStatus("ACTIVE");
        }
        
        savingsGoalRepository.save(goal);
        contributionRepository.delete(contribution);
    }

    private SavingsGoal getGoalWithPermissionCheck(String goalId, String userId) {
        return savingsGoalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(() -> new BusinessException("GOAL_NOT_FOUND", "Savings goal not found or permission denied"));
    }

    private ContributionResponse mapToResponse(Contribution contribution) {
        return ContributionResponse.builder()
                .id(contribution.getId())
                .goalId(contribution.getGoalId())
                .amount(contribution.getAmount())
                .notes(contribution.getNotes())
                .contributionDate(contribution.getContributionDate())
                .createdAt(contribution.getCreatedAt())
                .build();
    }
}
