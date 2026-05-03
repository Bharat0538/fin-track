package com.fintrack.common.event;

import lombok.Getter;

@Getter
public class SubscriptionDetectedEvent extends FinTrackEvent {
    private final String subscriptionId;
    private final String vendorName;

    public SubscriptionDetectedEvent(Object source, String subscriptionId, String vendorName) {
        super(source);
        this.subscriptionId = subscriptionId;
        this.vendorName = vendorName;
    }
}
