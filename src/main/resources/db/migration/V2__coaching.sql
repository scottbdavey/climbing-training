CREATE TABLE coach_speciality (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code       VARCHAR(48)  NOT NULL,
    name       VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_coach_speciality_code UNIQUE (code)
);

INSERT INTO coach_speciality (code, name) VALUES
    ('FINGER_STRENGTH', 'Finger strength'),
    ('STRENGTH_CONDITIONING', 'Strength & conditioning'),
    ('BOULDERING', 'Bouldering'),
    ('SPORT', 'Sport climbing'),
    ('TRAD', 'Trad climbing'),
    ('COMPETITION', 'Competition'),
    ('INJURY_REHAB', 'Injury rehab'),
    ('MOBILITY', 'Mobility'),
    ('YOUTH', 'Youth coaching'),
    ('TECHNIQUE', 'Technique'),
    ('MENTAL_TRAINING', 'Mental training');

CREATE TABLE coach_profile (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id           BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    bio               VARCHAR(2000),
    accepting_clients BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    version           INTEGER     NOT NULL DEFAULT 0,
    CONSTRAINT ux_coach_profile_user UNIQUE (user_id)
);

CREATE TABLE coach_profile_speciality (
    coach_profile_id    BIGINT NOT NULL REFERENCES coach_profile (id) ON DELETE CASCADE,
    coach_speciality_id BIGINT NOT NULL REFERENCES coach_speciality (id),
    PRIMARY KEY (coach_profile_id, coach_speciality_id)
);

CREATE TABLE coach_invite (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    inviter_user_id  BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    direction        VARCHAR(24)  NOT NULL,
    -- Email invites keep the address so a later registration with it surfaces the invite.
    invitee_email    VARCHAR(320),
    invitee_user_id  BIGINT REFERENCES app_user (id) ON DELETE CASCADE,
    -- SHA-256 of the shareable code; the raw code is only returned/emailed once.
    invite_code_hash VARCHAR(64),
    status           VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
    expires_at       TIMESTAMPTZ  NOT NULL,
    responded_at     TIMESTAMPTZ,
    accepted_by_user_id BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version          INTEGER      NOT NULL DEFAULT 0,
    CONSTRAINT ck_coach_invite_direction CHECK (direction IN ('COACH_TO_CLIENT', 'CLIENT_TO_COACH')),
    CONSTRAINT ck_coach_invite_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'REVOKED', 'EXPIRED')),
    CONSTRAINT ck_coach_invite_target CHECK (invitee_email IS NOT NULL OR invite_code_hash IS NOT NULL)
);

CREATE UNIQUE INDEX ux_coach_invite_code ON coach_invite (invite_code_hash) WHERE invite_code_hash IS NOT NULL;
CREATE INDEX ix_coach_invite_inviter ON coach_invite (inviter_user_id);
CREATE INDEX ix_coach_invite_invitee_user ON coach_invite (invitee_user_id);
CREATE INDEX ix_coach_invite_invitee_email ON coach_invite (invitee_email);

CREATE TABLE coach_client (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    coach_user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    client_user_id   BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    status           VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    started_at       TIMESTAMPTZ NOT NULL,
    ended_at         TIMESTAMPTZ,
    ended_by_user_id BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    version          INTEGER     NOT NULL DEFAULT 0,
    CONSTRAINT ck_coach_client_status CHECK (status IN ('ACTIVE', 'ENDED')),
    CONSTRAINT ck_coach_client_not_self CHECK (coach_user_id <> client_user_id),
    CONSTRAINT ck_coach_client_ended CHECK ((status = 'ENDED') = (ended_at IS NOT NULL))
);

-- Re-linking after an end creates a new row, so only ACTIVE rows must be unique.
CREATE UNIQUE INDEX ux_coach_client_active ON coach_client (coach_user_id, client_user_id) WHERE status = 'ACTIVE';
CREATE INDEX ix_coach_client_client ON coach_client (client_user_id);
