package com.fintrack.invoice.service;

import com.fintrack.common.event.InvoiceDueEvent;
import com.fintrack.invoice.entity.Invoice;
import com.fintrack.invoice.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvoiceSchedulerService {

    private final InvoiceRepository invoiceRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Scheduled(cron = "0 0 9 * * *") // Every day at 9 AM
    @Transactional(readOnly = true)
    public void checkAndPublishDueInvoices() {
        log.info("Checking for invoices due in 3 days");
        LocalDate targetDueDate = LocalDate.now().plusDays(3);
        
        List<Invoice> dueInvoices = invoiceRepository.findByDueDateAndStatus(targetDueDate, "APPROVED");
        
        for (Invoice invoice : dueInvoices) {
            log.info("Publishing InvoiceDueEvent for Invoice {}", invoice.getId());
            eventPublisher.publishEvent(new InvoiceDueEvent(this, invoice.getId(), invoice.getOrgId()));
        }
    }
}
