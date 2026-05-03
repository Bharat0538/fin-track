package com.fintrack.auth.repository;

import com.fintrack.auth.entity.UserRole;
import com.fintrack.auth.entity.UserRoleId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRoleRepository extends JpaRepository<UserRole, UserRoleId> {
}