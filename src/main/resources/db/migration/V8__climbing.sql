-- Climbing (SPEC §4.6): user-owned climbs (reusable, to track projects), one climbing session per actual
-- session, and one row per attempt. Grades are stored as entered; analytics use normalized_difficulty.
-- Gym links (gym_id) arrive with gyms (§4.9).

CREATE TABLE climb (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name            VARCHAR(200),
    discipline      VARCHAR(16)  NOT NULL,
    grade_id        BIGINT       NOT NULL REFERENCES grade (id),
    crag_text       VARCHAR(200),
    board_type      VARCHAR(16),
    board_angle_deg SMALLINT,
    is_project      BOOLEAN      NOT NULL DEFAULT FALSE,
    sent_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version         INTEGER      NOT NULL DEFAULT 0,
    CONSTRAINT ck_climb_discipline CHECK (discipline IN ('BOULDER', 'SPORT', 'TRAD', 'TOP_ROPE', 'BOARD')),
    CONSTRAINT ck_climb_board_type CHECK (board_type IN ('MOONBOARD', 'KILTER', 'TENSION', 'OTHER')),
    CONSTRAINT ck_climb_board_angle CHECK (board_angle_deg BETWEEN 0 AND 70),
    CONSTRAINT ck_climb_board_fields CHECK (discipline = 'BOARD' OR (board_type IS NULL AND board_angle_deg IS NULL))
);

CREATE INDEX ix_climb_user ON climb (user_id, created_at DESC);

CREATE TABLE climbing_session (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actual_session_id BIGINT      NOT NULL REFERENCES actual_session (id) ON DELETE CASCADE,
    discipline_focus  VARCHAR(16),
    notes             VARCHAR(4000),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_climbing_session_actual UNIQUE (actual_session_id),
    CONSTRAINT ck_climbing_session_focus CHECK (discipline_focus IN ('BOULDER', 'SPORT', 'TRAD', 'TOP_ROPE', 'BOARD'))
);

CREATE TABLE climbing_attempt (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    climbing_session_id BIGINT       NOT NULL REFERENCES climbing_session (id) ON DELETE CASCADE,
    climb_id            BIGINT       NOT NULL REFERENCES climb (id) ON DELETE CASCADE,
    attempt_number      INTEGER      NOT NULL,
    style               VARCHAR(16)  NOT NULL,
    result              VARCHAR(16)  NOT NULL,
    highpoint_pct       SMALLINT,
    rest_before_s       INTEGER,
    rpe                 NUMERIC(3, 1),
    notes               VARCHAR(2000),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_climbing_attempt_number UNIQUE (climbing_session_id, attempt_number) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT ck_climbing_attempt_style CHECK (style IN ('ONSIGHT', 'FLASH', 'REDPOINT', 'REPEAT', 'WORKING')),
    CONSTRAINT ck_climbing_attempt_result CHECK (result IN ('SEND', 'FALL', 'HIGHPOINT', 'DOGGED', 'TOP_ROPE_CLEAN')),
    CONSTRAINT ck_climbing_attempt_highpoint CHECK (highpoint_pct BETWEEN 0 AND 100),
    CONSTRAINT ck_climbing_attempt_rpe CHECK (rpe BETWEEN 1 AND 10)
);

CREATE INDEX ix_climbing_attempt_climb ON climbing_attempt (climb_id);
