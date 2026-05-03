package com.fintrack.invoice.service;

import com.fintrack.common.event.InvoiceMatchedEvent;
import com.fintrack.common.exception.BusinessException;
import com.fintrack.invoice.entity.Invoice;
import com.fintrack.invoice.entity.PurchaseOrder;
import com.fintrack.invoice.repository.InvoiceRepository;
import com.fintrack.invoice.repository.PurchaseOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class POMatchingService {

    private final InvoiceRepository invoiceRepository;
    private final PurchaseOrderRepository poRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void matchInvoiceToPO(String invoiceId, String poId, String orgId) {
        Invoice invoice = invoiceRepository.findByIdAndOrgId(invoiceId, orgId)
                .orElseThrow(() -> new BusinessException("INVOICE_NOT_FOUND", "Invoice not found"));

        PurchaseOrder po = poRepository.findByIdAndOrgId(poId, orgId)
                .orElseThrow(() -> new BusinessException("PO_NOT_FOUND", "Purchase order not found"));

        if (!invoice.getVendor().getId().equals(po.getVendor().getId())) {
            throw new BusinessException("VENDOR_MISMATCH", "Invoice and PO vendors do not match");
        }

        invoice.setPurchaseOrder(po);
        invoiceRepository.save(invoice);

        log.info("Matched Invoice {} to PO {}", invoiceId, poId);
        eventPublisher.publishEvent(new InvoiceMatchedEvent(this, invoiceId, poId));
    }
}
