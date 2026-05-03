package com.fintrack.personal.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CategoryRequest {
    @NotBlank(message = "Category name is required")
    private String name;
    
    private String parentId;
    private String icon;
    private String color;
    
    @NotBlank(message = "Type is required (INCOME or EXPENSE)")
    private String type;
}
