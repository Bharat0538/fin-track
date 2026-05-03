package com.fintrack.category.service;

import com.fintrack.category.dto.CategoryRequest;
import com.fintrack.category.dto.CategoryResponse;
import com.fintrack.category.entity.Category;
import com.fintrack.category.entity.CategoryType;
import com.fintrack.category.entity.OwnerType;
import com.fintrack.category.repository.CategoryRepository;
import com.fintrack.common.exception.BusinessException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service("fintrackCategoryService")
@RequiredArgsConstructor
@Slf4j
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public List<CategoryResponse> getActiveCategories(UUID ownerId, OwnerType ownerType) {
        log.info("Fetching active categories for {} {}", ownerType, ownerId);
        List<Category> categories = categoryRepository.findAllActiveCategoriesForUserOrOrg(ownerId, ownerType);
        return categories.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<CategoryResponse> getActiveCategoriesByType(CategoryType type, UUID ownerId, OwnerType ownerType) {
        log.info("Fetching active {} categories for {} {}", type, ownerType, ownerId);
        List<Category> categories = categoryRepository.findActiveCategoriesByTypeForUserOrOrg(type, ownerId, ownerType);
        return categories.stream().map(this::mapToResponse).collect(Collectors.toList());
    }
    
    public List<CategoryResponse> getSystemCategories() {
        log.info("Fetching all system categories");
        return categoryRepository.findByOwnerIdIsNullAndIsSystemTrue()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public CategoryResponse createCategory(UUID ownerId, OwnerType ownerType, CategoryRequest request) {
        log.info("Creating new category '{}' for {} {}", request.getName(), ownerType, ownerId);

        String slug = generateSlug(request.getName(), ownerId, ownerType);

        Category category = Category.builder()
                .ownerId(ownerId)
                .ownerType(ownerType)
                .name(request.getName())
                .slug(slug)
                .type(request.getType())
                .icon(request.getIcon())
                .color(request.getColor())
                .displayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : 0)
                .isSystem(false)
                .isActive(true)
                .build();

        if (request.getParentId() != null) {
            Category parent = categoryRepository.findById(request.getParentId())
                    .orElseThrow(() -> new BusinessException("NOT_FOUND", "Parent category not found", 404));
            
            // Allow system categories to be parents for custom sub-categories
            if (!parent.isSystem() && (!parent.getOwnerId().equals(ownerId) || parent.getOwnerType() != ownerType)) {
                throw new IllegalArgumentException("Cannot set parent to a category you do not own");
            }
            category.setParent(parent);
        }

        Category savedCategory = categoryRepository.save(category);
        log.info("Created category with ID {}", savedCategory.getId());
        
        return mapToResponse(savedCategory);
    }

    @Transactional
    public CategoryResponse updateCategory(UUID id, UUID ownerId, OwnerType ownerType, CategoryRequest request) {
        log.info("Updating category {} for {} {}", id, ownerType, ownerId);

        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException("NOT_FOUND", "Category not found", 404));

        if (category.isSystem() || !category.getOwnerId().equals(ownerId) || category.getOwnerType() != ownerType) {
            throw new IllegalArgumentException("Cannot update system category or category you do not own");
        }

        category.setName(request.getName());
        category.setType(request.getType());
        category.setIcon(request.getIcon());
        category.setColor(request.getColor());
        
        if (request.getDisplayOrder() != null) {
            category.setDisplayOrder(request.getDisplayOrder());
        }

        // Only update parent if provided, null means no change/keep existing
        if (request.getParentId() != null) {
             Category parent = categoryRepository.findById(request.getParentId())
                    .orElseThrow(() -> new BusinessException("NOT_FOUND", "Parent category not found", 404));
             category.setParent(parent);
        }

        Category updatedCategory = categoryRepository.save(category);
        return mapToResponse(updatedCategory);
    }
    
    @Transactional
    public void deleteCategory(UUID id, UUID ownerId, OwnerType ownerType) {
        log.info("Deleting category {} for {} {}", id, ownerType, ownerId);

        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException("NOT_FOUND", "Category not found", 404));

        if (category.isSystem() || !category.getOwnerId().equals(ownerId) || category.getOwnerType() != ownerType) {
            throw new IllegalArgumentException("Cannot delete system category or category you do not own");
        }

        // Soft delete
        category.setActive(false);
        categoryRepository.save(category);
    }

    private String generateSlug(String name, UUID ownerId, OwnerType ownerType) {
        String baseSlug = name.toLowerCase()
                .replaceAll("[^a-z0-9\\s]", "")
                .replaceAll("\\s+", "-")
                .trim();
        
        String slug = baseSlug;
        int counter = 1;
        
        while (categoryRepository.findByOwnerIdAndOwnerTypeAndSlug(ownerId, ownerType, slug).isPresent()) {
            slug = baseSlug + "-" + counter++;
        }
        
        return slug;
    }

    public CategoryResponse mapToResponse(Category category) {
        CategoryResponse response = CategoryResponse.builder()
                .id(category.getId())
                .ownerId(category.getOwnerId())
                .ownerType(category.getOwnerType())
                .name(category.getName())
                .slug(category.getSlug())
                .type(category.getType())
                .icon(category.getIcon())
                .color(category.getColor())
                .isSystem(category.isSystem())
                .isActive(category.isActive())
                .displayOrder(category.getDisplayOrder())
                .createdAt(category.getCreatedAt())
                .build();

        if (category.getParent() != null) {
            response.setParentId(category.getParent().getId());
            response.setParentName(category.getParent().getName());
        }

        return response;
    }
}
