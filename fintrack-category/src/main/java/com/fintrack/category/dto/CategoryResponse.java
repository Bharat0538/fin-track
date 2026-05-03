package com.fintrack.category.dto;

import com.fintrack.category.entity.CategoryType;
import com.fintrack.category.entity.OwnerType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CategoryResponse {
    private UUID id;
    private UUID ownerId;
    private OwnerType ownerType;
    private String name;
    private String slug;
    private UUID parentId;
    private String parentName;
    private CategoryType type;
    private String icon;
    private String color;
    private boolean isSystem;
    private boolean isActive;
    private int displayOrder;
    private LocalDateTime createdAt;
}
