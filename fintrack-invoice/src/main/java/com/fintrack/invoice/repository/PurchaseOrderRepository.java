package com.fintrack.invoice.repository;

import com.fintrack.invoice.entity.PurchaseOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, String> {
    Page<PurchaseOrder> findByOrgId(String orgId, Pageable pageable);
    Optional<PurchaseOrder> findByIdAndOrgId(String id, String orgId);
    Optional<PurchaseOrder> findByPoNumberAndOrgId(String poNumber, String orgId);
    boolean existsByPoNumber(String poNumber);
}
