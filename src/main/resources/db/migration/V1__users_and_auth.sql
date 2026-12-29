CREATE TABLE app_user (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email              VARCHAR(320) NOT NULL,
    password_hash      VARCHAR(255),
    display_name       VARCHAR(100) NOT NULL,
    timezone           VARCHAR(64)  NOT NULL,
    unit_preference    VARCHAR(16)  NOT NULL DEFAULT 'METRIC',
    body_weight_kg     NUMERIC(5, 2),
    system_role        VARCHAR(16)  NOT NULL DEFAULT 'USER',
    status             VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    email_verified_at  TIMESTAMPTZ,
    failed_login_count INTEGER      NOT NULL DEFAULT 0,
    locked_until       TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version            INTEGER      NOT NULL DEFAULT 0,
    CONSTRAINT ck_app_user_unit_preference CHECK (unit_preference IN ('METRIC', 'IMPERIAL')),
    CONSTRAINT ck_app_user_system_role CHECK (system_role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_app_user_status CHECK (status IN ('ACTIVE', 'DELETED')),
    CONSTRAINT ck_app_user_body_weight CHECK (body_weight_kg IS NULL OR body_weight_kg > 0)
);

-- Emails are stored lower-cased; the expression index also guards against mixed-case duplicates.
CREATE UNIQUE INDEX ux_app_user_email ON app_user (lower(email));

CREATE TABLE refresh_token (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id        BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    token_hash     VARCHAR(64) NOT NULL,
    family_id      UUID        NOT NULL,
    expires_at     TIMESTAMPTZ NOT NULL,
    revoked_at     TIMESTAMPTZ,
    replaced_by_id BIGINT REFERENCES refresh_token (id) ON DELETE SET NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_refresh_token_hash ON refresh_token (token_hash);
CREATE INDEX ix_refresh_token_family ON refresh_token (family_id);
CREATE INDEX ix_refresh_token_user ON refresh_token (user_id);

CREATE TABLE one_time_token (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    purpose    VARCHAR(32) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_one_time_token_purpose CHECK (purpose IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET'))
);

CREATE UNIQUE INDEX ux_one_time_token_hash ON one_time_token (token_hash);
CREATE INDEX ix_one_time_token_user_purpose ON one_time_token (user_id, purpose);
