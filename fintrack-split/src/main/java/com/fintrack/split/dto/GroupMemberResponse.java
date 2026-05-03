package com.fintrack.split.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GroupMemberResponse {
    private String userId;
    private String nickname;
    private LocalDateTime joinedAt;
    private Boolean isActive;
}
