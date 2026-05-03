package com.fintrack.vendor.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VendorResponse {
    private String id;
    private String orgId;
    private String name;
    private String email;
    private String phone;
    private String address;
    private String taxId;
    private Integer paymentTerms;
    private String bankDetails;
    private Boolean isActive;
    private LocalDateTime createdAt;
}
