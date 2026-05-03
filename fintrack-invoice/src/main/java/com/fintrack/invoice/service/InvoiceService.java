package com.fintrack.invoice.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.invoice.dto.InvoiceRequest;
import com.fintrack.invoice.dto.InvoiceResponse;
import com.fintrack.invoice.dto.PaymentRequest;
import com.fintrack.invoice.dto.PaymentResponse;
import com.fintrack.invoice.entity.Invoice;
import com.fintrack.invoice.entity.PurchaseOrder;
import com.fintrack.invoice.repository.InvoiceRepository;
import com.fintrack.invoice.repository.PurchaseOrderRepository;
import com.fintrack.vendor.entity.Vendor;
import com.fintrack.vendor.repository.VendorRepository;
import com.fintrack.common.event.InvoiceCreatedEvent;
import com.fintrack.common.event.InvoicePaidEvent;
import org.springframework.context.ApplicationEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.stream.Collectors;
import java.util.List;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final VendorRepository vendorRepository;
    private final PurchaseOrderRepository poRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public InvoiceResponse createInvoice(String orgId, InvoiceRequest request) {
        // Validate vendor
        Vendor vendor = vendorRepository.findByIdAndOrgId(request.getVendorId(), orgId)
                .orElseThrow(() -> new BusinessException("VENDOR_NOT_FOUND", "Vendor not found"));

        // Check duplicate invoice number
        if (invoiceRepository.findByInvoiceNumberAndOrgId(request.getInvoiceNumber(), orgId).isPresent()) {
            throw new BusinessException("INVOICE_NUMBER_EXISTS",
                    "Invoice number already exists: " + request.getInvoiceNumber());
        }

        // Optional PO link
        PurchaseOrder po = null;
        if (request.getPoId() != null && !request.getPoId().isBlank()) {
            po = poRepository.findByIdAndOrgId(request.getPoId(), orgId)
                    .orElseThrow(() -> new BusinessException("PO_NOT_FOUND", "Purchase order not found"));
        }

        Invoice invoice = Invoice.builder()
                .orgId(orgId)
                .vendor(vendor)
                .purchaseOrder(po)
                .invoiceNumber(request.getInvoiceNumber())
                .amount(request.getAmount())
                .taxAmount(request.getTaxAmount())
                .totalAmount(request.getTotalAmount())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .invoiceDate(request.getInvoiceDate())
                .dueDate(request.getDueDate())
                .documentUrl(request.getDocumentUrl())
                // .lineItems(...) will map below
                .notes(request.getNotes())
                .build();

        final Invoice finalInvoice = invoice;
        if (request.getLineItems() != null) {
            List<com.fintrack.invoice.entity.InvoiceLineItem> items = request.getLineItems().stream()
                .map(item -> com.fintrack.invoice.entity.InvoiceLineItem.builder()
                    .invoice(finalInvoice)
                    .description(item.getDescription())
                    .quantity(item.getQuantity())
                    .unitPrice(item.getUnitPrice())
                    .totalPrice(item.getTotalPrice() != null ? item.getTotalPrice() : item.getQuantity().multiply(item.getUnitPrice()))
                    .build())
                .collect(Collectors.toList());
            invoice.setLineItems(items);
        }

        invoice = invoiceRepository.save(invoice);
        
        eventPublisher.publishEvent(new InvoiceCreatedEvent(this, invoice.getId(), invoice.getOrgId()));
        
        return mapToResponse(invoice);
    }

    public Page<InvoiceResponse> getInvoices(String orgId, Pageable pageable) {
        return invoiceRepository.findByOrgId(orgId, pageable).map(this::mapToResponse);
    }

    public InvoiceResponse getInvoiceById(String id, String orgId) {
        Invoice invoice = invoiceRepository.findByIdAndOrgId(id, orgId)
                .orElseThrow(() -> new BusinessException("INVOICE_NOT_FOUND", "Invoice not found"));
        return mapToResponse(invoice);
    }

    @Transactional
    public InvoiceResponse updateStatus(String id, String orgId, String newStatus) {
        Invoice invoice = invoiceRepository.findByIdAndOrgId(id, orgId)
                .orElseThrow(() -> new BusinessException("INVOICE_NOT_FOUND", "Invoice not found"));

        String current = invoice.getStatus();
        boolean valid = switch (newStatus) {
            case "APPROVED" -> "RECEIVED".equals(current);
            case "REJECTED" -> "RECEIVED".equals(current);
            case "PAID" -> "APPROVED".equals(current);
            case "CANCELLED" -> "RECEIVED".equals(current) || "APPROVED".equals(current);
            default -> false;
        };

        if (!valid) {
            throw new BusinessException("INVALID_STATUS_TRANSITION",
                    "Cannot transition from " + current + " to " + newStatus);
        }

        invoice.setStatus(newStatus);
        if ("PAID".equals(newStatus)) {
            invoice.setPaidDate(LocalDate.now());
        }

        invoice = invoiceRepository.save(invoice);
        
        if ("PAID".equals(newStatus)) {
            String vendorId = invoice.getVendor() != null ? invoice.getVendor().getId() : null;
            eventPublisher.publishEvent(new InvoicePaidEvent(
                    this, invoice.getId(), invoice.getOrgId(),
                    vendorId, invoice.getTotalAmount(), invoice.getCurrency(), invoice.getPaidDate()
            ));
        }
        
        return mapToResponse(invoice);
    }

    @Transactional
    public PaymentResponse payInvoice(String id, String orgId, PaymentRequest request) {
        Invoice invoice = invoiceRepository.findByIdAndOrgId(id, orgId)
                .orElseThrow(() -> new BusinessException("INVOICE_NOT_FOUND", "Invoice not found"));

        if (!"APPROVED".equals(invoice.getStatus())) {
            throw new BusinessException("INVALID_STATUS_TRANSITION", "Invoice must be in APPROVED state to be paid");
        }

        invoice.setStatus("PAID");
        invoice.setPaidDate(request.getPaidDate());
        if (request.getNotes() != null && !request.getNotes().isBlank()) {
            invoice.setNotes(invoice.getNotes() != null ? invoice.getNotes() + "\n" + request.getNotes() : request.getNotes());
        }

        invoice = invoiceRepository.save(invoice);

        String vendorId = invoice.getVendor() != null ? invoice.getVendor().getId() : null;
        eventPublisher.publishEvent(new InvoicePaidEvent(
                this, invoice.getId(), invoice.getOrgId(),
                vendorId, request.getAmount(), invoice.getCurrency(), invoice.getPaidDate()
        ));

        return PaymentResponse.builder()
                .id(invoice.getId())
                .status(invoice.getStatus())
                .paidDate(invoice.getPaidDate())
                .paidAmount(request.getAmount())
                .build();
    }

    private InvoiceResponse mapToResponse(Invoice invoice) {
        return InvoiceResponse.builder()
                .id(invoice.getId())
                .orgId(invoice.getOrgId())
                .vendorId(invoice.getVendor() != null ? invoice.getVendor().getId() : null)
                .vendorName(invoice.getVendor() != null ? invoice.getVendor().getName() : null)
                .poId(invoice.getPurchaseOrder() != null ? invoice.getPurchaseOrder().getId() : null)
                .poNumber(invoice.getPurchaseOrder() != null ? invoice.getPurchaseOrder().getPoNumber() : null)
                .invoiceNumber(invoice.getInvoiceNumber())
                .amount(invoice.getAmount())
                .taxAmount(invoice.getTaxAmount())
                .totalAmount(invoice.getTotalAmount())
                .currency(invoice.getCurrency())
                .status(invoice.getStatus())
                .invoiceDate(invoice.getInvoiceDate())
                .dueDate(invoice.getDueDate())
                .paidDate(invoice.getPaidDate())
                .documentUrl(invoice.getDocumentUrl())
                .ocrExtracted(invoice.getOcrExtracted())
                .ocrConfidence(invoice.getOcrConfidence())
                .lineItems(invoice.getLineItems() != null ? invoice.getLineItems().stream()
                    .map(item -> com.fintrack.invoice.dto.InvoiceLineItemDto.builder()
                        .id(item.getId())
                        .description(item.getDescription())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .totalPrice(item.getTotalPrice())
                        .build())
                    .collect(Collectors.toList()) : null)
                .notes(invoice.getNotes())
                .createdAt(invoice.getCreatedAt())
                .updatedAt(invoice.getUpdatedAt())
                .build();
    }
}
