--liquibase formatted sql

-- Logins (credentials) and refresh tokens. The user id here is the same id account-service uses for the
-- person's profile. Passwords are stored only as BCrypt hashes, refresh tokens only as SHA-256 hashes.

--changeset rideapp:001-credentials
CREATE TABLE credentials (
    user_id            UUID         PRIMARY KEY,
    email              VARCHAR(255) UNIQUE,
    phone              VARCHAR(20)  UNIQUE,
    password_hash      VARCHAR(100) NOT NULL,
    status             VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    failed_login_count INT          NOT NULL DEFAULT 0,
    locked_until       TIMESTAMPTZ,
    last_login_at      TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version            BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT credentials_email_or_phone CHECK (email IS NOT NULL OR phone IS NOT NULL),
    CONSTRAINT credentials_status CHECK (status IN ('ACTIVE', 'DISABLED'))
);
--rollback DROP TABLE credentials;

--changeset rideapp:001-credential-roles
CREATE TABLE credential_roles (
    user_id UUID        NOT NULL REFERENCES credentials (user_id) ON DELETE CASCADE,
    role    VARCHAR(20) NOT NULL,
    PRIMARY KEY (user_id, role),
    CONSTRAINT credential_roles_role CHECK (role IN ('RIDER', 'DRIVER', 'ADMIN'))
);
--rollback DROP TABLE credential_roles;

--changeset rideapp:001-refresh-tokens
CREATE TABLE refresh_tokens (
    id          UUID        PRIMARY KEY,
    user_id     UUID        NOT NULL REFERENCES credentials (user_id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL UNIQUE,
    family_id   UUID        NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    revoked_at  TIMESTAMPTZ,
    replaced_by UUID,
    version     BIGINT      NOT NULL DEFAULT 0
);
CREATE INDEX refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX refresh_tokens_family ON refresh_tokens (family_id);
--rollback DROP TABLE refresh_tokens;
