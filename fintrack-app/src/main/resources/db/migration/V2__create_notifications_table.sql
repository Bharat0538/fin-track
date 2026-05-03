-- V2: Create notifications table in notification schema
CREATE TABLE IF NOT EXISTS notification.notifications (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    title           VARCHAR(255) NOT NULL,
    message         TEXT NOT NULL,
    type            VARCHAR(50) NOT NULL, -- INFO, SUCCESS, WARNING, ERROR
    status          VARCHAR(20) NOT NULL DEFAULT 'UNREAD', -- UNREAD, READ, ARCHIVED
    related_entity_id UUID,
    related_entity_type VARCHAR(50),
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_notifications_user_id ON notification.notifications(user_id);
CREATE INDEX idx_notifications_status ON notification.notifications(status);
CREATE INDEX idx_notifications_created_at ON notification.notifications(created_at);
