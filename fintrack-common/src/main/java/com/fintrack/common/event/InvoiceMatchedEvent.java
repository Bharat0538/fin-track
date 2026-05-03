package com.fintrack.common.event;

import lombok.Getter;

@Getter
public class InvoiceMatchedEvent extends FinTrackEvent {
    private final String invoiceId;
    private final String purchaseOrderId;

    public InvoiceMatchedEvent(Object source, String invoiceId, String purchaseOrderId) {
        super(source);
        this.invoiceId = invoiceId;
        this.purchaseOrderId = purchaseOrderId;
    }
}
