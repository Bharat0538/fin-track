package com.fintrack.personal.repository;

import com.fintrack.personal.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, String> {
    
    @Query("SELECT c FROM Category c WHERE c.userId = :userId OR c.isSystem = true")
    List<Category> findUserAndSystemCategories(@Param("userId") String userId);

    Optional<Category> findByIdAndUserIdOrIdAndIsSystemTrue(String id1, String userId, String id2);
    
    Optional<Category> findByIdAndUserId(String id, String userId);
}
