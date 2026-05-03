package com.fintrack.personal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CategoryResponse {
    private String id;
    private String userId;
    private String name;
    private String parentId;
    private String icon;
    private String color;
    private String type;
    private Boolean isSystem;
    private LocalDateTime createdAt;
}
