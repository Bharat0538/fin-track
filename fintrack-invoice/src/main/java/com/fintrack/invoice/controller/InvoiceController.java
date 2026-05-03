package com.fintrack.invoice.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.invoice.dto.InvoiceRequest;
import com.fintrack.invoice.dto.InvoiceResponse;
import com.fintrack.invoice.dto.PaymentRequest;
import com.fintrack.invoice.dto.PaymentResponse;
import com.fintrack.invoice.service.InvoiceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/invoices")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService invoiceService;

    @PostMapping
    public ResponseEntity<ApiResponse<InvoiceResponse>> createInvoice(
            @Valid @RequestBody InvoiceRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        InvoiceResponse response = invoiceService.createInvoice(user.getOrgId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Invoice created successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<InvoiceResponse>>> getInvoices(
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        Page<InvoiceResponse> invoices = invoiceService.getInvoices(user.getOrgId(), pageable);
        return ResponseEntity.ok(ApiResponse.success(invoices, "Invoices retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<InvoiceResponse>> getInvoice(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        InvoiceResponse response = invoiceService.getInvoiceById(id, user.getOrgId());
        return ResponseEntity.ok(ApiResponse.success(response, "Invoice retrieved successfully"));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<InvoiceResponse>> updateStatus(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        String newStatus = body.get("status");
        InvoiceResponse response = invoiceService.updateStatus(id, user.getOrgId(), newStatus);
        return ResponseEntity.ok(ApiResponse.success(response, "Invoice status updated"));
    }

    @PostMapping("/{id}/pay")
    public ResponseEntity<ApiResponse<PaymentResponse>> payInvoice(
            @PathVariable String id,
            @Valid @RequestBody PaymentRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        PaymentResponse response = invoiceService.payInvoice(id, user.getOrgId(), request);
        return ResponseEntity.ok(ApiResponse.success(response, "Invoice marked as paid"));
    }
}
