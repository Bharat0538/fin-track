package com.fintrack.common.event;

import lombok.Getter;

@Getter
public class InvoiceDueEvent extends FinTrackEvent {
    private final String invoiceId;
    private final String orgId;

    public InvoiceDueEvent(Object source, String invoiceId, String orgId) {
        super(source);
        this.invoiceId = invoiceId;
        this.orgId = orgId;
    }
}
