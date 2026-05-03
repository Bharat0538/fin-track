package com.fintrack.invoice.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.invoice.dto.PurchaseOrderRequest;
import com.fintrack.invoice.dto.PurchaseOrderResponse;
import com.fintrack.invoice.entity.PurchaseOrder;
import com.fintrack.invoice.repository.PurchaseOrderRepository;
import com.fintrack.vendor.entity.Vendor;
import com.fintrack.vendor.repository.VendorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PurchaseOrderService {

    private final PurchaseOrderRepository poRepository;
    private final VendorRepository vendorRepository;

    @Transactional
    public PurchaseOrderResponse createPurchaseOrder(String orgId, String userId, PurchaseOrderRequest request) {
        // Validate vendor exists
        Vendor vendor = vendorRepository.findByIdAndOrgId(request.getVendorId(), orgId)
                .orElseThrow(() -> new BusinessException("VENDOR_NOT_FOUND", "Vendor not found"));

        // Validate PO number uniqueness
        if (poRepository.existsByPoNumber(request.getPoNumber())) {
            throw new BusinessException("PO_NUMBER_EXISTS", "Purchase order number already exists: " + request.getPoNumber());
        }

        PurchaseOrder po = PurchaseOrder.builder()
                .orgId(orgId)
                .vendor(vendor)
                .poNumber(request.getPoNumber())
                .totalAmount(request.getTotalAmount())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .issueDate(request.getIssueDate())
                .expiryDate(request.getExpiryDate())
                .description(request.getDescription())
                .lineItems(request.getLineItems())
                .createdBy(userId)
                .build();

        po = poRepository.save(po);
        return mapToResponse(po);
    }

    public Page<PurchaseOrderResponse> getPurchaseOrders(String orgId, Pageable pageable) {
        return poRepository.findByOrgId(orgId, pageable).map(this::mapToResponse);
    }

    public PurchaseOrderResponse getPurchaseOrderById(String id, String orgId) {
        PurchaseOrder po = poRepository.findByIdAndOrgId(id, orgId)
                .orElseThrow(() -> new BusinessException("PO_NOT_FOUND", "Purchase order not found"));
        return mapToResponse(po);
    }

    @Transactional
    public PurchaseOrderResponse updateStatus(String id, String orgId, String newStatus) {
        PurchaseOrder po = poRepository.findByIdAndOrgId(id, orgId)
                .orElseThrow(() -> new BusinessException("PO_NOT_FOUND", "Purchase order not found"));

        // Validate status transitions
        String current = po.getStatus();
        boolean valid = switch (newStatus) {
            case "CLOSED" -> "OPEN".equals(current);
            case "CANCELLED" -> "OPEN".equals(current);
            case "FULFILLED" -> "OPEN".equals(current) || "CLOSED".equals(current);
            default -> false;
        };

        if (!valid) {
            throw new BusinessException("INVALID_STATUS_TRANSITION",
                    "Cannot transition from " + current + " to " + newStatus);
        }

        po.setStatus(newStatus);
        po = poRepository.save(po);
        return mapToResponse(po);
    }

    private PurchaseOrderResponse mapToResponse(PurchaseOrder po) {
        return PurchaseOrderResponse.builder()
                .id(po.getId())
                .orgId(po.getOrgId())
                .vendorId(po.getVendor() != null ? po.getVendor().getId() : null)
                .vendorName(po.getVendor() != null ? po.getVendor().getName() : null)
                .poNumber(po.getPoNumber())
                .totalAmount(po.getTotalAmount())
                .currency(po.getCurrency())
                .status(po.getStatus())
                .issueDate(po.getIssueDate())
                .expiryDate(po.getExpiryDate())
                .description(po.getDescription())
                .lineItems(po.getLineItems())
                .createdBy(po.getCreatedBy())
                .createdAt(po.getCreatedAt())
                .build();
    }
}
