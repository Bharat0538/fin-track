package com.fintrack.category.repository;

import com.fintrack.category.entity.CategoryAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository("fintrackCategoryAliasRepository")
public interface CategoryAliasRepository extends JpaRepository<CategoryAlias, UUID> {
    
    Optional<CategoryAlias> findByAliasSlug(String aliasSlug);
}
