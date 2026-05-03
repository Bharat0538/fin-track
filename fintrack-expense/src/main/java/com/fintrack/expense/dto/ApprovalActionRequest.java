package com.fintrack.expense.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApprovalActionRequest {

    @NotBlank(message = "Action must be provided (APPROVE or REJECT)")
    private String action; // APPROVE or REJECT

    private String comments;
}
