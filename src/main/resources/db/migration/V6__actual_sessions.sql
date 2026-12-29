-- Actual sessions: what really happened (SPEC §4.5). One actual can satisfy many scheduled sessions; a
-- scheduled session links to at most one actual. Climbing sessions and attempts (§4.6) come later.

CREATE TABLE actual_session (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    athlete_user_id BIGINT        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    local_date      DATE          NOT NULL,
    started_at      TIMESTAMPTZ   NOT NULL,
    ended_at        TIMESTAMPTZ,
    timezone        VARCHAR(64)   NOT NULL,
    location_type   VARCHAR(8)    NOT NULL,
    location_text   VARCHAR(200),
    session_rpe     SMALLINT,
    felt            SMALLINT,
    notes           VARCHAR(4000),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version         INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT ck_actual_session_location CHECK (location_type IN ('GYM', 'HOME', 'CRAG', 'OTHER')),
    CONSTRAINT ck_actual_session_rpe CHECK (session_rpe BETWEEN 1 AND 10),
    CONSTRAINT ck_actual_session_felt CHECK (felt BETWEEN 1 AND 5),
    CONSTRAINT ck_actual_session_times CHECK (ended_at IS NULL OR ended_at > started_at)
);

CREATE INDEX ix_actual_session_athlete_date ON actual_session (athlete_user_id, local_date);

CREATE TABLE actual_session_link (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actual_session_id    BIGINT      NOT NULL REFERENCES actual_session (id) ON DELETE CASCADE,
    scheduled_session_id BIGINT      NOT NULL REFERENCES scheduled_session (id) ON DELETE CASCADE,
    linked_at            TIMESTAMPTZ NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_actual_session_link_scheduled UNIQUE (scheduled_session_id)
);

CREATE INDEX ix_actual_session_link_actual ON actual_session_link (actual_session_id);

CREATE TABLE actual_exercise (
    id                          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actual_session_id           BIGINT        NOT NULL REFERENCES actual_session (id) ON DELETE CASCADE,
    exercise_id                 BIGINT        NOT NULL REFERENCES exercise (id),
    sequence                    INTEGER       NOT NULL,
    prescription_id             BIGINT REFERENCES exercise_prescription (id) ON DELETE SET NULL,
    substituted_for_exercise_id BIGINT REFERENCES exercise (id),
    implement_equipment_id      BIGINT REFERENCES equipment (id),
    notes                       VARCHAR(2000),
    created_at                  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at                  TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX ix_actual_exercise_session ON actual_exercise (actual_session_id);
CREATE INDEX ix_actual_exercise_prescription ON actual_exercise (prescription_id);

CREATE TABLE actual_set (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actual_exercise_id  BIGINT        NOT NULL REFERENCES actual_exercise (id) ON DELETE CASCADE,
    set_number          SMALLINT      NOT NULL,
    prescription_set_id BIGINT REFERENCES prescription_set (id) ON DELETE SET NULL,
    reps                INTEGER,
    load_type           VARCHAR(24),
    load_value          NUMERIC(6, 2),
    duration_s          INTEGER,
    rest_after_s        INTEGER,
    tempo               VARCHAR(16),
    tut_s               INTEGER,
    edge_mm             INTEGER,
    grip_type           VARCHAR(24),
    rpe                 NUMERIC(3, 1),
    completed           BOOLEAN       NOT NULL DEFAULT TRUE,
    failure_note        VARCHAR(500),
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ux_actual_set_number UNIQUE (actual_exercise_id, set_number) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT ck_actual_set_load_type CHECK (load_type IN
        ('BODYWEIGHT', 'ADDED_KG', 'ASSISTED_KG', 'PERCENT_BODYWEIGHT', 'PERCENT_MAX', 'RPE')),
    CONSTRAINT ck_actual_set_grip CHECK (grip_type IN
        ('HALF_CRIMP', 'FULL_CRIMP', 'OPEN_HAND', 'THREE_FINGER_DRAG', 'PINCH', 'SLOPER', 'MIXED'))
);

CREATE INDEX ix_actual_set_prescription_set ON actual_set (prescription_set_id);
