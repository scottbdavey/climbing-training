CREATE TABLE training_plan (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_user_id      BIGINT        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    created_by_user_id BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    name               VARCHAR(200)  NOT NULL,
    description        VARCHAR(4000),
    goal_id            BIGINT REFERENCES goal (id) ON DELETE SET NULL,
    event_id           BIGINT REFERENCES training_event (id) ON DELETE SET NULL,
    status             VARCHAR(16)   NOT NULL DEFAULT 'DRAFT',
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version            INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT ck_training_plan_status CHECK (status IN ('DRAFT', 'ACTIVE', 'COMPLETED', 'ARCHIVED'))
);

CREATE INDEX ix_training_plan_owner ON training_plan (owner_user_id);

CREATE TABLE training_phase (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    plan_id    BIGINT        NOT NULL REFERENCES training_plan (id) ON DELETE CASCADE,
    type       VARCHAR(24)   NOT NULL,
    name       VARCHAR(200)  NOT NULL,
    sequence   INTEGER       NOT NULL,
    notes      VARCHAR(4000),
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_training_phase_type CHECK (type IN
        ('BASE', 'STRENGTH', 'POWER', 'POWER_ENDURANCE', 'PEAK', 'DELOAD', 'RECOVERY', 'TRIP', 'OTHER')),
    -- Deferred so phases can be reordered by renumbering within one transaction.
    CONSTRAINT ux_training_phase_sequence UNIQUE (plan_id, sequence) DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE training_phase_adaptation (
    phase_id      BIGINT   NOT NULL REFERENCES training_phase (id) ON DELETE CASCADE,
    adaptation_id BIGINT   NOT NULL REFERENCES adaptation (id),
    priority      SMALLINT NOT NULL,
    PRIMARY KEY (phase_id, adaptation_id),
    CONSTRAINT ck_training_phase_adaptation_priority CHECK (priority BETWEEN 1 AND 3)
);

-- Weeks are 7 days from start_date. Non-overlap within a plan is checked by the service under the plan's
-- optimistic lock; week numbers are derived from date order rather than stored.
CREATE TABLE training_week (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    phase_id   BIGINT        NOT NULL REFERENCES training_phase (id) ON DELETE CASCADE,
    start_date DATE          NOT NULL,
    intent     VARCHAR(200),
    notes      VARCHAR(4000),
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX ix_training_week_phase ON training_week (phase_id);

CREATE TABLE planned_session (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    week_id                BIGINT        NOT NULL REFERENCES training_week (id) ON DELETE CASCADE,
    author_user_id         BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    title                  VARCHAR(200)  NOT NULL,
    session_type           VARCHAR(24)   NOT NULL,
    planned_day_offset     SMALLINT      NOT NULL,
    estimated_duration_min INTEGER,
    intensity              SMALLINT,
    coach_notes            VARCHAR(4000),
    status                 VARCHAR(16)   NOT NULL DEFAULT 'ACTIVE',
    cancel_reason          VARCHAR(24),
    created_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version                INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT ck_planned_session_type CHECK (session_type IN ('HANGBOARD', 'LIMIT_BOULDERING', 'POWER',
        'POWER_ENDURANCE', 'ENDURANCE_ARC', 'STRENGTH', 'MOBILITY', 'ROUTE_VOLUME', 'OUTDOOR', 'TRIP_DAY', 'REST',
        'OTHER')),
    CONSTRAINT ck_planned_session_day CHECK (planned_day_offset BETWEEN 0 AND 6),
    CONSTRAINT ck_planned_session_duration CHECK (estimated_duration_min IS NULL OR estimated_duration_min > 0),
    CONSTRAINT ck_planned_session_intensity CHECK (intensity IS NULL OR intensity BETWEEN 1 AND 10),
    CONSTRAINT ck_planned_session_status CHECK (status IN ('ACTIVE', 'CANCELLED')),
    CONSTRAINT ck_planned_session_cancel CHECK ((status = 'CANCELLED') = (cancel_reason IS NOT NULL)),
    CONSTRAINT ck_planned_session_cancel_reason CHECK (cancel_reason IN ('COACH_REMOVED', 'DELETED_BY_AUTHOR',
        'CANCELLED_BY_ATHLETE'))
);

CREATE INDEX ix_planned_session_week ON planned_session (week_id);
CREATE INDEX ix_planned_session_author ON planned_session (author_user_id);

CREATE TABLE scheduled_session (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    planned_session_id BIGINT      NOT NULL REFERENCES planned_session (id) ON DELETE CASCADE,
    athlete_user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    scheduled_date     DATE        NOT NULL,
    scheduled_time     TIME,
    timezone           VARCHAR(64) NOT NULL,
    original_date      DATE        NOT NULL,
    moved_by_user_id   BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    moved_at           TIMESTAMPTZ,
    status             VARCHAR(16) NOT NULL DEFAULT 'SCHEDULED',
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    version            INTEGER     NOT NULL DEFAULT 0,
    CONSTRAINT ux_scheduled_session_planned UNIQUE (planned_session_id),
    CONSTRAINT ck_scheduled_session_status CHECK (status IN
        ('SCHEDULED', 'COMPLETED', 'PARTIAL', 'SKIPPED', 'CANCELLED'))
);

CREATE INDEX ix_scheduled_session_athlete_date ON scheduled_session (athlete_user_id, scheduled_date);

CREATE TABLE exercise_prescription (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    planned_session_id     BIGINT        NOT NULL REFERENCES planned_session (id) ON DELETE CASCADE,
    exercise_id            BIGINT        NOT NULL REFERENCES exercise (id),
    implement_equipment_id BIGINT REFERENCES equipment (id),
    sequence               INTEGER       NOT NULL,
    notes                  VARCHAR(2000),
    sets                   SMALLINT,
    reps                   INTEGER,
    load_type              VARCHAR(24),
    load_value             NUMERIC(6, 2),
    duration_s             INTEGER,
    rest_between_reps_s    INTEGER,
    rest_between_sets_s    INTEGER,
    tempo                  VARCHAR(16),
    tut_s                  INTEGER,
    edge_mm                INTEGER,
    grip_type              VARCHAR(24),
    target_rpe             NUMERIC(3, 1),
    target_grade_id        BIGINT REFERENCES grade (id),
    created_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_exercise_prescription_load_type CHECK (load_type IN
        ('BODYWEIGHT', 'ADDED_KG', 'ASSISTED_KG', 'PERCENT_BODYWEIGHT', 'PERCENT_MAX', 'RPE')),
    CONSTRAINT ck_exercise_prescription_grip CHECK (grip_type IN
        ('HALF_CRIMP', 'FULL_CRIMP', 'OPEN_HAND', 'THREE_FINGER_DRAG', 'PINCH', 'SLOPER', 'MIXED'))
);

CREATE INDEX ix_exercise_prescription_session ON exercise_prescription (planned_session_id);
CREATE INDEX ix_exercise_prescription_exercise ON exercise_prescription (exercise_id);

CREATE TABLE prescription_set (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    prescription_id BIGINT        NOT NULL REFERENCES exercise_prescription (id) ON DELETE CASCADE,
    set_number      SMALLINT      NOT NULL,
    reps            INTEGER,
    load_type       VARCHAR(24),
    load_value      NUMERIC(6, 2),
    duration_s      INTEGER,
    rest_after_s    INTEGER,
    tempo           VARCHAR(16),
    tut_s           INTEGER,
    edge_mm         INTEGER,
    grip_type       VARCHAR(24),
    target_rpe      NUMERIC(3, 1),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ux_prescription_set_number UNIQUE (prescription_id, set_number) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT ck_prescription_set_load_type CHECK (load_type IN
        ('BODYWEIGHT', 'ADDED_KG', 'ASSISTED_KG', 'PERCENT_BODYWEIGHT', 'PERCENT_MAX', 'RPE')),
    CONSTRAINT ck_prescription_set_grip CHECK (grip_type IN
        ('HALF_CRIMP', 'FULL_CRIMP', 'OPEN_HAND', 'THREE_FINGER_DRAG', 'PINCH', 'SLOPER', 'MIXED'))
);
