package com.fintrack.budget.repository;

import com.fintrack.budget.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DepartmentRepository extends JpaRepository<Department, String> {
    List<Department> findByOrgId(String orgId);
    Optional<Department> findByIdAndOrgId(String id, String orgId);
    boolean existsByNameAndOrgId(String name, String orgId);
    boolean existsByIdAndOrgId(String id, String orgId);
}
