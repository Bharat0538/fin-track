package com.fintrack.vendor.repository;

import com.fintrack.vendor.entity.VendorSpend;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface VendorSpendRepository extends JpaRepository<VendorSpend, String> {
    
    @Query("SELECT v.vendorId, SUM(v.amount) " +
           "FROM VendorSpend v " +
           "WHERE v.orgId = :orgId AND v.spendDate BETWEEN :startDate AND :endDate " +
           "GROUP BY v.vendorId")
    List<Object[]> findSpendByVendorAndDateRange(@Param("orgId") String orgId, 
                                                 @Param("startDate") LocalDate startDate, 
                                                 @Param("endDate") LocalDate endDate);
                                                 
    @Query("SELECT v.vendorId, FUNCTION('TO_CHAR', v.spendDate, 'YYYY-MM'), SUM(v.amount) " +
           "FROM VendorSpend v " +
           "WHERE v.orgId = :orgId " +
           "GROUP BY v.vendorId, FUNCTION('TO_CHAR', v.spendDate, 'YYYY-MM')")
    List<Object[]> findMonthlySpendByVendor(@Param("orgId") String orgId);
}
