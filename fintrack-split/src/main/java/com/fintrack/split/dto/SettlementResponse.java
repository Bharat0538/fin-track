package com.fintrack.split.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SettlementResponse {
    private String id;
    private String groupId;
    private String fromUser;
    private String toUser;
    private BigDecimal amount;
    private String currency;
    private String notes;
    private LocalDateTime settledAt;
}
