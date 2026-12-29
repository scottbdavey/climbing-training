-- Injuries (SPEC §4.10): health data, so the athlete gives explicit consent before the first one is stored
-- (§7.3). Visible to all active coaches unless the athlete restricts an injury to chosen coaches.

ALTER TABLE app_user ADD COLUMN health_data_consent_at TIMESTAMPTZ;

CREATE TABLE injury (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id       BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    body_area     VARCHAR(16)  NOT NULL,
    side          VARCHAR(8)   NOT NULL,
    severity      SMALLINT     NOT NULL,
    status        VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    onset_date    DATE         NOT NULL,
    resolved_date DATE,
    notes         VARCHAR(4000),
    visibility    VARCHAR(24)  NOT NULL DEFAULT 'ALL_COACHES',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version       INTEGER      NOT NULL DEFAULT 0,
    CONSTRAINT ck_injury_body_area CHECK (body_area IN ('FINGER_A2', 'FINGER_A4', 'FINGER_OTHER', 'WRIST',
        'ELBOW', 'SHOULDER', 'NECK', 'BACK', 'KNEE', 'ANKLE', 'HIP', 'OTHER')),
    CONSTRAINT ck_injury_side CHECK (side IN ('LEFT', 'RIGHT', 'BOTH', 'NA')),
    CONSTRAINT ck_injury_severity CHECK (severity BETWEEN 1 AND 5),
    CONSTRAINT ck_injury_status CHECK (status IN ('ACTIVE', 'RECOVERING', 'RESOLVED')),
    CONSTRAINT ck_injury_visibility CHECK (visibility IN ('ALL_COACHES', 'SELECTED_COACHES')),
    CONSTRAINT ck_injury_dates CHECK (resolved_date IS NULL OR resolved_date >= onset_date)
);

CREATE INDEX ix_injury_user ON injury (user_id, onset_date DESC);

CREATE TABLE injury_coach_access (
    injury_id     BIGINT NOT NULL REFERENCES injury (id) ON DELETE CASCADE,
    coach_user_id BIGINT NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    PRIMARY KEY (injury_id, coach_user_id)
);
