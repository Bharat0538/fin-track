package com.fintrack.vendor.repository;

import com.fintrack.vendor.entity.Vendor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VendorRepository extends JpaRepository<Vendor, String> {
    Page<Vendor> findByOrgId(String orgId, Pageable pageable);
    Optional<Vendor> findByIdAndOrgId(String id, String orgId);
}
