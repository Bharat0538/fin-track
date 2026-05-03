package com.fintrack.category.repository;

import com.fintrack.category.entity.Category;
import com.fintrack.category.entity.CategoryType;
import com.fintrack.category.entity.OwnerType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository("fintrackCategoryRepository")
public interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findByOwnerIdAndOwnerTypeAndIsSystemFalse(UUID ownerId, OwnerType ownerType);

    List<Category> findByOwnerIdIsNullAndIsSystemTrue();

    @Query("SELECT c FROM CoreCategory c WHERE c.isActive = true AND (c.isSystem = true OR (c.ownerId = :ownerId AND c.ownerType = :ownerType)) ORDER BY c.displayOrder, c.name")
    List<Category> findAllActiveCategoriesForUserOrOrg(UUID ownerId, OwnerType ownerType);

    @Query("SELECT c FROM CoreCategory c WHERE c.isActive = true AND c.type = :type AND (c.isSystem = true OR (c.ownerId = :ownerId AND c.ownerType = :ownerType)) ORDER BY c.displayOrder, c.name")
    List<Category> findActiveCategoriesByTypeForUserOrOrg(CategoryType type, UUID ownerId, OwnerType ownerType);

    Optional<Category> findByOwnerIdAndOwnerTypeAndSlug(UUID ownerId, OwnerType ownerType, String slug);

    Optional<Category> findBySlugAndIsSystemTrue(String slug);
}
