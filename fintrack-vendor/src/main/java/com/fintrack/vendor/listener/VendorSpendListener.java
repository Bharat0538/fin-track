package com.fintrack.vendor.listener;

import com.fintrack.common.event.InvoicePaidEvent;
import com.fintrack.vendor.entity.VendorSpend;
import com.fintrack.vendor.repository.VendorSpendRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class VendorSpendListener {

    private final VendorSpendRepository vendorSpendRepository;

    @Async
    @EventListener
    @Transactional
    public void handleInvoicePaid(InvoicePaidEvent event) {
        if (event.getVendorId() == null) {
            log.warn("InvoicePaidEvent received without vendorId for invoice: {}", event.getInvoiceId());
            return;
        }

        log.info("Recording vendor spend for invoice: {}", event.getInvoiceId());
        
        VendorSpend spend = VendorSpend.builder()
                .orgId(event.getOrgId())
                .vendorId(event.getVendorId())
                .sourceId(event.getInvoiceId())
                .sourceType("INVOICE")
                .amount(event.getAmount())
                .currency(event.getCurrency())
                .spendDate(event.getPaidDate() != null ? event.getPaidDate() : java.time.LocalDate.now())
                .build();
                
        vendorSpendRepository.save(spend);
    }
}
