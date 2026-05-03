package com.fintrack.common.event;

import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
public class InvoicePaidEvent extends FinTrackEvent {
    private final String invoiceId;
    private final String orgId;
    private final String vendorId;
    private final BigDecimal amount;
    private final String currency;
    private final LocalDate paidDate;

    public InvoicePaidEvent(Object source, String invoiceId, String orgId, String vendorId, BigDecimal amount,
            String currency, LocalDate paidDate) {
        super(source);
        this.invoiceId = invoiceId;
        this.orgId = orgId;
        this.vendorId = vendorId;
        this.amount = amount;
        this.currency = currency;
        this.paidDate = paidDate;
    }
}
