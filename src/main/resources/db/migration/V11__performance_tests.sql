-- Performance tests (maxes, SPEC §4.12): what PERCENT_MAX prescriptions resolve against.

CREATE TABLE performance_test (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    athlete_user_id      BIGINT        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    exercise_id          BIGINT        NOT NULL REFERENCES exercise (id),
    tested_on            DATE          NOT NULL,
    recorded_by_user_id  BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    edge_mm              INTEGER,
    grip_type            VARCHAR(24),
    duration_s           INTEGER,
    reps                 INTEGER,
    load_type            VARCHAR(24)   NOT NULL,
    load_value           NUMERIC(6, 2),
    body_weight_kg_at_test NUMERIC(5, 2),
    notes                VARCHAR(2000),
    actual_session_id    BIGINT REFERENCES actual_session (id) ON DELETE SET NULL,
    created_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_performance_test_load_type CHECK (load_type IN ('ADDED_KG', 'ASSISTED_KG', 'BODYWEIGHT')),
    CONSTRAINT ck_performance_test_load CHECK ((load_type = 'BODYWEIGHT') = (load_value IS NULL)),
    CONSTRAINT ck_performance_test_grip CHECK (grip_type IN
        ('HALF_CRIMP', 'FULL_CRIMP', 'OPEN_HAND', 'THREE_FINGER_DRAG', 'PINCH', 'SLOPER', 'MIXED'))
);

CREATE INDEX ix_performance_test_lookup ON performance_test (athlete_user_id, exercise_id, tested_on DESC);
