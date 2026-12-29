-- Gyms and equipment (SPEC §4.9). Gyms are user-contributed with open editing; every change is written to
-- the audit log so admins can revert it or merge duplicates. Circuit grades (§4.7) sit on the boulder scale.

CREATE TABLE gym (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name               VARCHAR(200) NOT NULL,
    city               VARCHAR(100) NOT NULL,
    country            VARCHAR(100) NOT NULL,
    created_by_user_id BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    merged_into_gym_id BIGINT REFERENCES gym (id),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version            INTEGER      NOT NULL DEFAULT 0
);

CREATE INDEX ix_gym_city ON gym (lower(city));

CREATE TABLE gym_equipment (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    gym_id           BIGINT       NOT NULL REFERENCES gym (id) ON DELETE CASCADE,
    equipment_id     BIGINT       NOT NULL REFERENCES equipment (id),
    notes            VARCHAR(500),
    added_by_user_id BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_gym_equipment UNIQUE (gym_id, equipment_id)
);

CREATE TABLE gym_circuit_grade (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    gym_id         BIGINT        NOT NULL REFERENCES gym (id) ON DELETE CASCADE,
    colour         VARCHAR(40)   NOT NULL,
    min_normalized NUMERIC(5, 2) NOT NULL,
    max_normalized NUMERIC(5, 2) NOT NULL,
    sort_order     INTEGER       NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ux_gym_circuit_colour UNIQUE (gym_id, colour) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT ck_gym_circuit_range CHECK (min_normalized <= max_normalized)
);

CREATE TABLE gym_audit_log (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    gym_id        BIGINT      NOT NULL REFERENCES gym (id) ON DELETE CASCADE,
    actor_user_id BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    action        VARCHAR(24) NOT NULL,
    before        JSONB,
    after         JSONB,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_gym_audit_action CHECK (action IN ('CREATED', 'UPDATED', 'EQUIPMENT_ADDED',
        'EQUIPMENT_REMOVED', 'CIRCUIT_UPDATED', 'MERGED', 'REVERTED'))
);

CREATE INDEX ix_gym_audit_gym ON gym_audit_log (gym_id, created_at DESC);

CREATE TABLE user_gym (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    gym_id     BIGINT      NOT NULL REFERENCES gym (id) ON DELETE CASCADE,
    is_primary BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_user_gym UNIQUE (user_id, gym_id)
);

CREATE UNIQUE INDEX ux_user_gym_primary ON user_gym (user_id) WHERE is_primary;

CREATE TABLE user_equipment (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    equipment_id BIGINT       NOT NULL REFERENCES equipment (id),
    location     VARCHAR(8)   NOT NULL,
    notes        VARCHAR(500),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_user_equipment UNIQUE (user_id, equipment_id, location),
    CONSTRAINT ck_user_equipment_location CHECK (location IN ('HOME', 'PORTABLE'))
);

ALTER TABLE actual_session ADD COLUMN gym_id BIGINT REFERENCES gym (id) ON DELETE SET NULL;
ALTER TABLE climb ADD COLUMN gym_id BIGINT REFERENCES gym (id) ON DELETE SET NULL;
