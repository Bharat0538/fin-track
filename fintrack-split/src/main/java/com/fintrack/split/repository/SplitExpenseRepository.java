package com.fintrack.split.repository;

import com.fintrack.split.entity.SplitExpense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SplitExpenseRepository extends JpaRepository<SplitExpense, String> {
    List<SplitExpense> findByGroupId(String groupId);
}
