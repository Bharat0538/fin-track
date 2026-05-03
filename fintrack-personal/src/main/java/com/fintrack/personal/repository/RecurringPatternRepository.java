package com.fintrack.personal.repository;

import com.fintrack.personal.entity.RecurringPattern;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RecurringPatternRepository extends JpaRepository<RecurringPattern, UUID> {
    List<RecurringPattern> findByUserIdAndIsActiveTrue(UUID userId);
    
    Optional<RecurringPattern> findByUserIdAndNormalizedName(UUID userId, String normalizedName);
}
