package com.fintrack.invoice.repository;

import com.fintrack.invoice.entity.Invoice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, String> {
    Page<Invoice> findByOrgId(String orgId, Pageable pageable);
    Optional<Invoice> findByIdAndOrgId(String id, String orgId);
    Optional<Invoice> findByInvoiceNumberAndOrgId(String invoiceNumber, String orgId);
    List<Invoice> findByOrgIdAndStatus(String orgId, String status);
    List<Invoice> findByDueDateAndStatus(LocalDate dueDate, String status);
}
