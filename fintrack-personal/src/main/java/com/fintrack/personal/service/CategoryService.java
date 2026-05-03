package com.fintrack.personal.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.personal.dto.CategoryRequest;
import com.fintrack.personal.dto.CategoryResponse;
import com.fintrack.personal.entity.Category;
import com.fintrack.personal.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CategoryService {

    private final CategoryRepository categoryRepository;

    @Transactional
    public CategoryResponse createCategory(String userId, CategoryRequest request) {
        Category category = Category.builder()
                .userId(userId)
                .name(request.getName())
                .parentId(request.getParentId())
                .icon(request.getIcon())
                .color(request.getColor())
                .type(request.getType())
                .isSystem(false)
                .build();

        Category saved = categoryRepository.save(category);
        return mapToResponse(saved);
    }

    public List<CategoryResponse> getCategories(String userId) {
        return categoryRepository.findUserAndSystemCategories(userId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public CategoryResponse getCategoryById(String id, String userId) {
        Category category = categoryRepository.findByIdAndUserIdOrIdAndIsSystemTrue(id, userId, id)
                .orElseThrow(() -> new BusinessException("CATEGORY_NOT_FOUND", "Category not found"));
        return mapToResponse(category);
    }

    @Transactional
    public CategoryResponse updateCategory(String id, String userId, CategoryRequest request) {
        Category category = categoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("CATEGORY_NOT_FOUND", "Category not found or you don't have permission to edit system categories"));

        category.setName(request.getName());
        category.setParentId(request.getParentId());
        category.setIcon(request.getIcon());
        category.setColor(request.getColor());
        category.setType(request.getType());

        Category saved = categoryRepository.save(category);
        return mapToResponse(saved);
    }

    @Transactional
    public void deleteCategory(String id, String userId) {
        Category category = categoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("CATEGORY_NOT_FOUND", "Category not found or you don't have permission to delete system categories"));
        
        categoryRepository.delete(category);
    }

    private CategoryResponse mapToResponse(Category category) {
        return CategoryResponse.builder()
                .id(category.getId())
                .userId(category.getUserId())
                .name(category.getName())
                .parentId(category.getParentId())
                .icon(category.getIcon())
                .color(category.getColor())
                .type(category.getType())
                .isSystem(category.getIsSystem())
                .createdAt(category.getCreatedAt())
                .build();
    }
}
