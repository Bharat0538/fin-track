package com.fintrack.expense.repository;

import com.fintrack.expense.entity.ApprovalRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, String> {
    List<ApprovalRequest> findByExpenseId(String expenseId);
    List<ApprovalRequest> findByApproverIdAndStatus(String approverId, String status);
}
