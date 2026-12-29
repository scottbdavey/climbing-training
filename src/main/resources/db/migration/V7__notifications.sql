-- In-app notifications (SPEC §4.11). The payload is a snapshot (names, titles, dates) taken when the
-- notification is created, so it reads the same even if the session is later renamed or removed.

CREATE TABLE notification (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    recipient_user_id BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    type              VARCHAR(24) NOT NULL,
    payload           JSONB       NOT NULL DEFAULT '{}'::jsonb,
    read_at           TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_notification_type CHECK (type IN
        ('INVITE_RECEIVED', 'INVITE_ACCEPTED', 'INVITE_DECLINED', 'RELATIONSHIP_ENDED', 'SESSION_ADDED',
         'SESSION_MOVED', 'SESSION_COMPLETED', 'SESSIONS_REMOVED'))
);

CREATE INDEX ix_notification_recipient ON notification (recipient_user_id, created_at DESC);
CREATE INDEX ix_notification_unread ON notification (recipient_user_id) WHERE read_at IS NULL;
