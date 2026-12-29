CREATE TABLE equipment (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code       VARCHAR(48)  NOT NULL,
    name       VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_equipment_code UNIQUE (code)
);

INSERT INTO equipment (code, name) VALUES
    ('HANGBOARD', 'Hangboard'),
    ('LIFTING_EDGE', 'Lifting edge'),
    ('CAMPUS_BOARD', 'Campus board'),
    ('SPRAY_WALL', 'Spray wall'),
    ('SYSTEM_BOARD', 'System board'),
    ('MOONBOARD', 'MoonBoard'),
    ('KILTER', 'Kilter Board'),
    ('TENSION_BOARD', 'Tension Board'),
    ('GRASSHOPPER_BOARD', 'Grasshopper Board'),
    ('PINCH_BLOCK', 'Pinch block'),
    ('PULL_UP_BAR', 'Pull-up bar'),
    ('RINGS', 'Gymnastic rings'),
    ('DIP_BARS', 'Dip bars'),
    ('BARBELL', 'Barbell'),
    ('DUMBBELLS', 'Dumbbells'),
    ('KETTLEBELL', 'Kettlebell'),
    ('WEIGHT_PLATES', 'Weight plates'),
    ('WEIGHT_VEST', 'Weight vest'),
    ('PULLEY', 'Pulley system'),
    ('RESISTANCE_BAND', 'Resistance band'),
    ('BENCH', 'Bench'),
    ('SQUAT_RACK', 'Squat rack'),
    ('BOULDER_WALL', 'Bouldering wall'),
    ('LEAD_WALL', 'Lead wall'),
    ('AUTO_BELAY', 'Auto-belay');

CREATE TABLE exercise (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    slug           VARCHAR(120)  NOT NULL,
    name           VARCHAR(200)  NOT NULL,
    description    VARCHAR(4000),
    category       VARCHAR(16)   NOT NULL,
    visibility     VARCHAR(16)   NOT NULL,
    owner_user_id  BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    deleted_at     TIMESTAMPTZ,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version        INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT ck_exercise_category CHECK (category IN
        ('FINGER', 'STRENGTH', 'POWER', 'ENDURANCE', 'MOBILITY', 'TECHNIQUE', 'ANTAGONIST', 'CORE', 'WARMUP')),
    CONSTRAINT ck_exercise_visibility CHECK (visibility IN ('GLOBAL', 'PRIVATE')),
    -- Private exercises may lose their owner on account deletion (SPEC §7.3) but global ones never have one.
    CONSTRAINT ck_exercise_global_unowned CHECK (visibility = 'PRIVATE' OR owner_user_id IS NULL)
);

-- Seeds match global exercises on slug; private slugs only need to be unique per owner.
CREATE UNIQUE INDEX ux_exercise_global_slug ON exercise (slug) WHERE visibility = 'GLOBAL';
CREATE UNIQUE INDEX ux_exercise_private_slug ON exercise (owner_user_id, slug) WHERE visibility = 'PRIVATE';
CREATE INDEX ix_exercise_owner ON exercise (owner_user_id);

CREATE TABLE exercise_metric (
    exercise_id BIGINT      NOT NULL REFERENCES exercise (id) ON DELETE CASCADE,
    metric      VARCHAR(16) NOT NULL,
    PRIMARY KEY (exercise_id, metric),
    CONSTRAINT ck_exercise_metric CHECK (metric IN
        ('REPS', 'LOAD', 'DURATION', 'REST', 'EDGE_SIZE', 'GRIP', 'TEMPO', 'GRADE', 'MOVES'))
);

CREATE TABLE exercise_adaptation (
    exercise_id   BIGINT      NOT NULL REFERENCES exercise (id) ON DELETE CASCADE,
    adaptation_id BIGINT      NOT NULL REFERENCES adaptation (id),
    emphasis      VARCHAR(16) NOT NULL,
    PRIMARY KEY (exercise_id, adaptation_id),
    CONSTRAINT ck_exercise_adaptation_emphasis CHECK (emphasis IN ('PRIMARY', 'SECONDARY'))
);

CREATE INDEX ix_exercise_adaptation_adaptation ON exercise_adaptation (adaptation_id);

-- Within a requirement group the equipment are alternatives (OR); every group is required (AND).
CREATE TABLE exercise_equipment_requirement (
    exercise_id       BIGINT   NOT NULL REFERENCES exercise (id) ON DELETE CASCADE,
    equipment_id      BIGINT   NOT NULL REFERENCES equipment (id),
    requirement_group SMALLINT NOT NULL,
    PRIMARY KEY (exercise_id, equipment_id),
    CONSTRAINT ck_exercise_equipment_group CHECK (requirement_group >= 1)
);

CREATE INDEX ix_exercise_equipment_equipment ON exercise_equipment_requirement (equipment_id);

CREATE TABLE exercise_variation (
    exercise_id           BIGINT      NOT NULL REFERENCES exercise (id) ON DELETE CASCADE,
    variation_exercise_id BIGINT      NOT NULL REFERENCES exercise (id) ON DELETE CASCADE,
    relation              VARCHAR(16) NOT NULL,
    PRIMARY KEY (exercise_id, variation_exercise_id),
    CONSTRAINT ck_exercise_variation_relation CHECK (relation IN ('EASIER', 'HARDER', 'ALTERNATIVE')),
    CONSTRAINT ck_exercise_variation_not_self CHECK (exercise_id <> variation_exercise_id)
);

CREATE TABLE exercise_instruction (
    exercise_id BIGINT        NOT NULL REFERENCES exercise (id) ON DELETE CASCADE,
    step_number SMALLINT      NOT NULL,
    text        VARCHAR(1000) NOT NULL,
    cue         VARCHAR(300),
    safety_note VARCHAR(500),
    PRIMARY KEY (exercise_id, step_number),
    CONSTRAINT ck_exercise_instruction_step CHECK (step_number >= 1)
);

CREATE TABLE exercise_video (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    exercise_id      BIGINT        NOT NULL REFERENCES exercise (id) ON DELETE CASCADE,
    url              VARCHAR(2000) NOT NULL,
    provider         VARCHAR(16)   NOT NULL,
    title            VARCHAR(200),
    start_s          INTEGER,
    end_s            INTEGER,
    added_by_user_id BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_exercise_video_provider CHECK (provider IN ('YOUTUBE', 'VIMEO', 'INSTAGRAM', 'OTHER')),
    CONSTRAINT ck_exercise_video_https CHECK (url LIKE 'https://%'),
    CONSTRAINT ck_exercise_video_range CHECK (
        (start_s IS NULL OR start_s >= 0) AND (end_s IS NULL OR start_s IS NULL OR end_s > start_s))
);

CREATE INDEX ix_exercise_video_exercise ON exercise_video (exercise_id);

-- Body areas are shared with injuries (SPEC §4.10) so substitutions can filter unsafe exercises.
CREATE TABLE exercise_body_area (
    exercise_id BIGINT      NOT NULL REFERENCES exercise (id) ON DELETE CASCADE,
    body_area   VARCHAR(16) NOT NULL,
    load_level  VARCHAR(16) NOT NULL,
    PRIMARY KEY (exercise_id, body_area),
    CONSTRAINT ck_exercise_body_area CHECK (body_area IN ('FINGER_A2', 'FINGER_A4', 'FINGER_OTHER', 'WRIST',
        'ELBOW', 'SHOULDER', 'NECK', 'BACK', 'KNEE', 'ANKLE', 'HIP', 'OTHER')),
    CONSTRAINT ck_exercise_body_area_load CHECK (load_level IN ('LOW', 'MODERATE', 'HIGH'))
);
