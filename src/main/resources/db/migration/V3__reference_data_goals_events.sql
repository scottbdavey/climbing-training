-- Reference data -------------------------------------------------------------------------------------------

CREATE TABLE adaptation (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code       VARCHAR(48)  NOT NULL,
    name       VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_adaptation_code UNIQUE (code)
);

INSERT INTO adaptation (code, name) VALUES
    ('FINGER_STRENGTH', 'Finger strength'),
    ('POWER', 'Power'),
    ('POWER_ENDURANCE', 'Power endurance'),
    ('ENDURANCE', 'Endurance'),
    ('STRENGTH', 'Strength'),
    ('TECHNIQUE', 'Technique'),
    ('MOBILITY', 'Mobility'),
    ('CORE', 'Core'),
    ('ANTAGONIST', 'Antagonist');

CREATE TABLE grade_system (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code       VARCHAR(24)  NOT NULL,
    name       VARCHAR(100) NOT NULL,
    discipline VARCHAR(16)  NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_grade_system_code UNIQUE (code),
    CONSTRAINT ck_grade_system_discipline CHECK (discipline IN ('BOULDER', 'ROUTE'))
);

INSERT INTO grade_system (code, name, discipline) VALUES
    ('V', 'V scale (Hueco)', 'BOULDER'),
    ('FONT', 'Fontainebleau', 'BOULDER'),
    ('GYM_CIRCUIT', 'Gym circuit', 'BOULDER'),
    ('FRENCH', 'French sport', 'ROUTE'),
    ('YDS', 'Yosemite Decimal System', 'ROUTE'),
    ('UIAA', 'UIAA', 'ROUTE'),
    ('EWBANK', 'Ewbank', 'ROUTE'),
    ('BRITISH_TECH', 'British technical', 'ROUTE');

-- normalized_difficulty is on the discipline's scale (SPEC §4.7): boulder = V number, route = French step
-- index (5a = 10, one point per step including '+'). Values are approximate and admin-editable.
-- Gym circuits have no fixed grades; they are mapped per gym.
CREATE TABLE grade (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    grade_system_id       BIGINT       NOT NULL REFERENCES grade_system (id),
    label                 VARCHAR(16)  NOT NULL,
    sort_order            INTEGER      NOT NULL,
    normalized_difficulty NUMERIC(5, 2) NOT NULL,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_grade_system_label UNIQUE (grade_system_id, label)
);

CREATE INDEX ix_grade_system_order ON grade (grade_system_id, sort_order);

INSERT INTO grade (grade_system_id, label, sort_order, normalized_difficulty)
SELECT s.id, g.label, g.ord, g.norm
FROM grade_system s
JOIN (VALUES
    ('V', 'VB', 1, -1), ('V', 'V0', 2, 0), ('V', 'V1', 3, 1), ('V', 'V2', 4, 2), ('V', 'V3', 5, 3),
    ('V', 'V4', 6, 4), ('V', 'V5', 7, 5), ('V', 'V6', 8, 6), ('V', 'V7', 9, 7), ('V', 'V8', 10, 8),
    ('V', 'V9', 11, 9), ('V', 'V10', 12, 10), ('V', 'V11', 13, 11), ('V', 'V12', 14, 12), ('V', 'V13', 15, 13),
    ('V', 'V14', 16, 14), ('V', 'V15', 17, 15), ('V', 'V16', 18, 16), ('V', 'V17', 19, 17),

    ('FONT', '3', 1, -1), ('FONT', '4', 2, -0.5), ('FONT', '4+', 3, 0), ('FONT', '5', 4, 1), ('FONT', '5+', 5, 2),
    ('FONT', '6A', 6, 3), ('FONT', '6A+', 7, 3.5), ('FONT', '6B', 8, 4), ('FONT', '6B+', 9, 4.5),
    ('FONT', '6C', 10, 5), ('FONT', '6C+', 11, 5.5), ('FONT', '7A', 12, 6), ('FONT', '7A+', 13, 7),
    ('FONT', '7B', 14, 8), ('FONT', '7B+', 15, 8.5), ('FONT', '7C', 16, 9), ('FONT', '7C+', 17, 10),
    ('FONT', '8A', 18, 11), ('FONT', '8A+', 19, 12), ('FONT', '8B', 20, 13), ('FONT', '8B+', 21, 14),
    ('FONT', '8C', 22, 15), ('FONT', '8C+', 23, 16), ('FONT', '9A', 24, 17),

    ('FRENCH', '4a', 1, 7), ('FRENCH', '4b', 2, 8), ('FRENCH', '4c', 3, 9),
    ('FRENCH', '5a', 4, 10), ('FRENCH', '5a+', 5, 11), ('FRENCH', '5b', 6, 12), ('FRENCH', '5b+', 7, 13),
    ('FRENCH', '5c', 8, 14), ('FRENCH', '5c+', 9, 15), ('FRENCH', '6a', 10, 16), ('FRENCH', '6a+', 11, 17),
    ('FRENCH', '6b', 12, 18), ('FRENCH', '6b+', 13, 19), ('FRENCH', '6c', 14, 20), ('FRENCH', '6c+', 15, 21),
    ('FRENCH', '7a', 16, 22), ('FRENCH', '7a+', 17, 23), ('FRENCH', '7b', 18, 24), ('FRENCH', '7b+', 19, 25),
    ('FRENCH', '7c', 20, 26), ('FRENCH', '7c+', 21, 27), ('FRENCH', '8a', 22, 28), ('FRENCH', '8a+', 23, 29),
    ('FRENCH', '8b', 24, 30), ('FRENCH', '8b+', 25, 31), ('FRENCH', '8c', 26, 32), ('FRENCH', '8c+', 27, 33),
    ('FRENCH', '9a', 28, 34), ('FRENCH', '9a+', 29, 35), ('FRENCH', '9b', 30, 36), ('FRENCH', '9b+', 31, 37),
    ('FRENCH', '9c', 32, 38),

    ('YDS', '5.5', 1, 7), ('YDS', '5.6', 2, 8.5), ('YDS', '5.7', 3, 10), ('YDS', '5.8', 4, 12),
    ('YDS', '5.9', 5, 14), ('YDS', '5.10a', 6, 16), ('YDS', '5.10b', 7, 17), ('YDS', '5.10c', 8, 18),
    ('YDS', '5.10d', 9, 19), ('YDS', '5.11a', 10, 20), ('YDS', '5.11b', 11, 20.5), ('YDS', '5.11c', 12, 21),
    ('YDS', '5.11d', 13, 22), ('YDS', '5.12a', 14, 23), ('YDS', '5.12b', 15, 24), ('YDS', '5.12c', 16, 25),
    ('YDS', '5.12d', 17, 26), ('YDS', '5.13a', 18, 27), ('YDS', '5.13b', 19, 28), ('YDS', '5.13c', 20, 29),
    ('YDS', '5.13d', 21, 30), ('YDS', '5.14a', 22, 31), ('YDS', '5.14b', 23, 32), ('YDS', '5.14c', 24, 33),
    ('YDS', '5.14d', 25, 34), ('YDS', '5.15a', 26, 35), ('YDS', '5.15b', 27, 36), ('YDS', '5.15c', 28, 37),
    ('YDS', '5.15d', 29, 38),

    ('UIAA', '4', 1, 7), ('UIAA', '4+', 2, 8), ('UIAA', '5-', 3, 9), ('UIAA', '5', 4, 10), ('UIAA', '5+', 5, 11),
    ('UIAA', '6-', 6, 12.5), ('UIAA', '6', 7, 14), ('UIAA', '6+', 8, 16), ('UIAA', '7-', 9, 17),
    ('UIAA', '7', 10, 18), ('UIAA', '7+', 11, 19), ('UIAA', '8-', 12, 20.5), ('UIAA', '8', 13, 22),
    ('UIAA', '8+', 14, 23), ('UIAA', '9-', 15, 24.5), ('UIAA', '9', 16, 26), ('UIAA', '9+', 17, 27.5),
    ('UIAA', '10-', 18, 29), ('UIAA', '10', 19, 30), ('UIAA', '10+', 20, 31.5), ('UIAA', '11-', 21, 33),
    ('UIAA', '11', 22, 34), ('UIAA', '11+', 23, 35), ('UIAA', '12-', 24, 36), ('UIAA', '12', 25, 37),

    ('EWBANK', '12', 1, 7), ('EWBANK', '13', 2, 8), ('EWBANK', '14', 3, 9), ('EWBANK', '15', 4, 10),
    ('EWBANK', '16', 5, 12), ('EWBANK', '17', 6, 14), ('EWBANK', '18', 7, 16), ('EWBANK', '19', 8, 17),
    ('EWBANK', '20', 9, 18), ('EWBANK', '21', 10, 19), ('EWBANK', '22', 11, 20), ('EWBANK', '23', 12, 21),
    ('EWBANK', '24', 13, 22), ('EWBANK', '25', 14, 23), ('EWBANK', '26', 15, 24), ('EWBANK', '27', 16, 25),
    ('EWBANK', '28', 17, 26.5), ('EWBANK', '29', 18, 28), ('EWBANK', '30', 19, 29), ('EWBANK', '31', 20, 30),
    ('EWBANK', '32', 21, 31), ('EWBANK', '33', 22, 32.5), ('EWBANK', '34', 23, 33.5), ('EWBANK', '35', 24, 34.5),

    ('BRITISH_TECH', '4a', 1, 10), ('BRITISH_TECH', '4b', 2, 12), ('BRITISH_TECH', '4c', 3, 14),
    ('BRITISH_TECH', '5a', 4, 16.5), ('BRITISH_TECH', '5b', 5, 18.5), ('BRITISH_TECH', '5c', 6, 20.5),
    ('BRITISH_TECH', '6a', 7, 22.5), ('BRITISH_TECH', '6b', 8, 25), ('BRITISH_TECH', '6c', 9, 28),
    ('BRITISH_TECH', '7a', 10, 31), ('BRITISH_TECH', '7b', 11, 34)
) AS g (system_code, label, ord, norm) ON g.system_code = s.code;

-- Preferred display systems (SPEC §4.1). Referencing the code keeps the user table free of reference-data ids.
ALTER TABLE app_user
    ADD COLUMN preferred_boulder_grade_system VARCHAR(24) REFERENCES grade_system (code),
    ADD COLUMN preferred_route_grade_system   VARCHAR(24) REFERENCES grade_system (code);

-- Goals & events -------------------------------------------------------------------------------------------

CREATE TABLE goal (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         BIGINT        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    title           VARCHAR(200)  NOT NULL,
    description     VARCHAR(4000),
    discipline      VARCHAR(16),
    target_grade_id BIGINT REFERENCES grade (id),
    target_date     DATE,
    status          VARCHAR(16)   NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version         INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT ck_goal_discipline CHECK (discipline IN ('BOULDER', 'SPORT', 'TRAD', 'ALPINE', 'OTHER')),
    CONSTRAINT ck_goal_status CHECK (status IN ('ACTIVE', 'ACHIEVED', 'ABANDONED'))
);

CREATE INDEX ix_goal_user ON goal (user_id);

CREATE TABLE goal_adaptation (
    goal_id       BIGINT   NOT NULL REFERENCES goal (id) ON DELETE CASCADE,
    adaptation_id BIGINT   NOT NULL REFERENCES adaptation (id),
    priority      SMALLINT NOT NULL,
    PRIMARY KEY (goal_id, adaptation_id),
    CONSTRAINT ck_goal_adaptation_priority CHECK (priority BETWEEN 1 AND 3)
);

CREATE TABLE training_event (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name       VARCHAR(200) NOT NULL,
    type       VARCHAR(24)  NOT NULL,
    location   VARCHAR(200),
    start_date DATE         NOT NULL,
    end_date   DATE         NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version    INTEGER      NOT NULL DEFAULT 0,
    CONSTRAINT ck_training_event_type CHECK (type IN ('TRIP', 'COMPETITION', 'PROJECT_SEASON', 'OTHER')),
    CONSTRAINT ck_training_event_dates CHECK (end_date >= start_date)
);

CREATE INDEX ix_training_event_user_start ON training_event (user_id, start_date);
