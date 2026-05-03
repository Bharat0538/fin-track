package com.fintrack.common.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
public abstract class FinTrackEvent extends ApplicationEvent {
    private final String eventId;
    private final LocalDateTime occurredAt;

    public FinTrackEvent(Object source) {
        super(source);
        this.eventId = UUID.randomUUID().toString();
        this.occurredAt = LocalDateTime.now();
    }
}
