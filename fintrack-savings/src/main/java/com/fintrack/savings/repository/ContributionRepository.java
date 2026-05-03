package com.fintrack.savings.repository;

import com.fintrack.savings.entity.Contribution;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContributionRepository extends JpaRepository<Contribution, String> {
    Page<Contribution> findByGoalIdOrderByContributionDateDesc(String goalId, Pageable pageable);
    List<Contribution> findByGoalId(String goalId);
}
