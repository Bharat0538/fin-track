package com.fintrack.split.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GroupResponse {
    private String id;
    private String name;
    private String description;
    private String createdBy;
    private String inviteCode;
    private String currency;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private List<GroupMemberResponse> members;
}
