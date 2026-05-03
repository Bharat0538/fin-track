package com.fintrack.budget.service;

import com.fintrack.budget.dto.DepartmentRequest;
import com.fintrack.budget.dto.DepartmentResponse;
import com.fintrack.budget.entity.Department;
import com.fintrack.budget.repository.DepartmentRepository;
import com.fintrack.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    @Transactional
    public DepartmentResponse createDepartment(String orgId, DepartmentRequest request) {
        if (departmentRepository.existsByNameAndOrgId(request.getName(), orgId)) {
            throw new BusinessException("DEPARTMENT_EXISTS", "A department with this name already exists in your organization");
        }

        Department parent = null;
        if (request.getParentId() != null && !request.getParentId().isBlank()) {
            parent = departmentRepository.findByIdAndOrgId(request.getParentId(), orgId)
                    .orElseThrow(() -> new BusinessException("PARENT_NOT_FOUND", "Parent department not found"));
        }

        Department department = Department.builder()
                .orgId(orgId)
                .name(request.getName())
                .headUserId(request.getHeadUserId())
                .parent(parent)
                .build();

        return mapToResponse(departmentRepository.save(department));
    }

    public List<DepartmentResponse> getDepartments(String orgId) {
        return departmentRepository.findByOrgId(orgId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public DepartmentResponse getDepartmentById(String id, String orgId) {
        Department department = departmentRepository.findByIdAndOrgId(id, orgId)
                .orElseThrow(() -> new BusinessException("DEPARTMENT_NOT_FOUND", "Department not found"));
        return mapToResponse(department);
    }

    @Transactional
    public DepartmentResponse updateDepartment(String id, String orgId, DepartmentRequest request) {
        Department department = departmentRepository.findByIdAndOrgId(id, orgId)
                .orElseThrow(() -> new BusinessException("DEPARTMENT_NOT_FOUND", "Department not found"));

        if (!department.getName().equals(request.getName()) && departmentRepository.existsByNameAndOrgId(request.getName(), orgId)) {
            throw new BusinessException("DEPARTMENT_EXISTS", "A department with this name already exists in your organization");
        }

        Department parent = null;
        if (request.getParentId() != null && !request.getParentId().isBlank()) {
            if (request.getParentId().equals(id)) {
                throw new BusinessException("INVALID_PARENT", "A department cannot be its own parent");
            }
            parent = departmentRepository.findByIdAndOrgId(request.getParentId(), orgId)
                    .orElseThrow(() -> new BusinessException("PARENT_NOT_FOUND", "Parent department not found"));
        }

        department.setName(request.getName());
        department.setHeadUserId(request.getHeadUserId());
        department.setParent(parent);

        return mapToResponse(departmentRepository.save(department));
    }

    @Transactional
    public void deleteDepartment(String id, String orgId) {
        Department department = departmentRepository.findByIdAndOrgId(id, orgId)
                .orElseThrow(() -> new BusinessException("DEPARTMENT_NOT_FOUND", "Department not found"));
        
        if (!department.getSubDepartments().isEmpty()) {
            throw new BusinessException("DEPARTMENT_HAS_CHILDREN", "Cannot delete department with sub-departments");
        }

        departmentRepository.delete(department);
    }

    private DepartmentResponse mapToResponse(Department department) {
        return DepartmentResponse.builder()
                .id(department.getId())
                .orgId(department.getOrgId())
                .name(department.getName())
                .headUserId(department.getHeadUserId())
                .parentId(department.getParent() != null ? department.getParent().getId() : null)
                .createdAt(department.getCreatedAt())
                .build();
    }
}
