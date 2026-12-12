CREATE TABLE users (
    id UUID PRIMARY KEY,
    full_name VARCHAR(160) NOT NULL,
    email_normalized VARCHAR(320) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_users_email_normalized CHECK (email_normalized = LOWER(email_normalized)),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'EXCLUSION_PENDING', 'ANONYMIZED')),
    CONSTRAINT uq_users_email UNIQUE (email_normalized)
);

CREATE TABLE user_credentials (
    user_id UUID PRIMARY KEY REFERENCES users (id),
    password_hash VARCHAR(100) NOT NULL,
    failed_login_attempts SMALLINT NOT NULL DEFAULT 0,
    locked_until TIMESTAMPTZ,
    password_changed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_user_credentials_failed_attempts CHECK (failed_login_attempts BETWEEN 0 AND 3),
    CONSTRAINT ck_user_credentials_lock_state CHECK (locked_until IS NULL OR failed_login_attempts = 3)
);

CREATE TABLE roles (
    role_code VARCHAR(32) PRIMARY KEY,
    description VARCHAR(160) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_roles_code CHECK (role_code IN ('ADMIN_GLOBAL', 'GERENTE', 'BARBEIRO', 'CLIENTE'))
);

INSERT INTO roles (role_code, description) VALUES
    ('ADMIN_GLOBAL', 'Administrador global da plataforma'),
    ('GERENTE', 'Gerente de uma barbearia'),
    ('BARBEIRO', 'Profissional vinculado a uma barbearia'),
    ('CLIENTE', 'Cliente da plataforma');

CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users (id),
    role_code VARCHAR(32) NOT NULL REFERENCES roles (role_code),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    assigned_by UUID REFERENCES users (id),
    PRIMARY KEY (user_id, role_code)
);

CREATE TABLE user_contacts (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    contact_type VARCHAR(16) NOT NULL,
    value_normalized VARCHAR(320) NOT NULL,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_user_contacts_type CHECK (contact_type IN ('EMAIL', 'PHONE')),
    CONSTRAINT uq_user_contacts_value UNIQUE (user_id, contact_type, value_normalized)
);

CREATE INDEX ix_user_contacts_user_type ON user_contacts (user_id, contact_type);

CREATE TABLE user_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    session_id_sha256 CHAR(64) NOT NULL,
    device_label VARCHAR(160),
    user_agent VARCHAR(512),
    ip_address VARCHAR(45),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_activity_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT uq_user_sessions_session_hash UNIQUE (session_id_sha256),
    CONSTRAINT ck_user_sessions_hash_length CHECK (CHAR_LENGTH(session_id_sha256) = 64)
);

CREATE INDEX ix_user_sessions_user_active ON user_sessions (user_id, revoked_at, last_activity_at);

CREATE TABLE mfa_methods (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    method_type VARCHAR(16) NOT NULL,
    secret_ciphertext BYTEA,
    destination_normalized VARCHAR(320),
    enabled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_mfa_methods_type CHECK (method_type IN ('TOTP', 'EMAIL')),
    CONSTRAINT ck_mfa_methods_material CHECK (
        (method_type = 'TOTP' AND secret_ciphertext IS NOT NULL AND destination_normalized IS NULL)
        OR (method_type = 'EMAIL' AND secret_ciphertext IS NULL AND destination_normalized IS NOT NULL)
    ),
    CONSTRAINT uq_mfa_methods_user_type UNIQUE (user_id, method_type)
);

CREATE TABLE recovery_codes (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    generation_id UUID NOT NULL,
    code_sha256 CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    used_at TIMESTAMPTZ,
    CONSTRAINT uq_recovery_codes_user_hash UNIQUE (user_id, code_sha256),
    CONSTRAINT ck_recovery_codes_hash_length CHECK (CHAR_LENGTH(code_sha256) = 64)
);

CREATE INDEX ix_recovery_codes_active ON recovery_codes (user_id, generation_id, used_at);

CREATE TABLE password_history (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    password_hash VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX ix_password_history_user_date ON password_history (user_id, created_at DESC);

CREATE TABLE user_terms_acceptances (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    document_type VARCHAR(16) NOT NULL,
    document_version VARCHAR(40) NOT NULL,
    accepted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_user_terms_document_type CHECK (document_type IN ('TERMS', 'PRIVACY')),
    CONSTRAINT uq_user_terms_version UNIQUE (user_id, document_type, document_version)
);

CREATE TABLE invitations (
    id UUID PRIMARY KEY,
    email_normalized VARCHAR(320) NOT NULL,
    role_code VARCHAR(32) NOT NULL REFERENCES roles (role_code),
    barbershop_id UUID,
    token_sha256 CHAR(64) NOT NULL,
    invited_by UUID NOT NULL REFERENCES users (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    accepted_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT uq_invitations_token UNIQUE (token_sha256),
    CONSTRAINT ck_invitations_email_normalized CHECK (email_normalized = LOWER(email_normalized)),
    CONSTRAINT ck_invitations_token_hash_length CHECK (CHAR_LENGTH(token_sha256) = 64),
    CONSTRAINT ck_invitations_local_role CHECK (
        (role_code IN ('GERENTE', 'BARBEIRO') AND barbershop_id IS NOT NULL)
        OR (role_code = 'ADMIN_GLOBAL' AND barbershop_id IS NULL)
    )
);

CREATE INDEX ix_invitations_email_status ON invitations (email_normalized, accepted_at, revoked_at, expires_at);

CREATE TABLE password_reset_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    token_sha256 CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    CONSTRAINT uq_password_reset_tokens_hash UNIQUE (token_sha256),
    CONSTRAINT ck_password_reset_tokens_hash_length CHECK (CHAR_LENGTH(token_sha256) = 64)
);

CREATE INDEX ix_password_reset_tokens_user_expiry ON password_reset_tokens (user_id, expires_at, used_at);

CREATE TABLE mfa_login_challenges (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    challenge_sha256 CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    CONSTRAINT uq_mfa_login_challenge_hash UNIQUE (challenge_sha256),
    CONSTRAINT ck_mfa_login_challenge_hash_length CHECK (CHAR_LENGTH(challenge_sha256) = 64)
);

CREATE INDEX ix_mfa_login_challenge_expiry ON mfa_login_challenges (expires_at, consumed_at);

CREATE TABLE contact_verification_challenges (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    contact_type VARCHAR(16) NOT NULL,
    destination_normalized VARCHAR(320) NOT NULL,
    purpose VARCHAR(24) NOT NULL,
    code_hmac BYTEA NOT NULL,
    failed_attempts SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    CONSTRAINT ck_contact_challenges_type CHECK (contact_type IN ('EMAIL', 'PHONE')),
    CONSTRAINT ck_contact_challenges_purpose CHECK (purpose IN ('VERIFY_CONTACT', 'MFA', 'ACCOUNT_LINK')),
    CONSTRAINT ck_contact_challenges_attempts CHECK (failed_attempts BETWEEN 0 AND 10)
);

CREATE INDEX ix_contact_challenges_user_expiry ON contact_verification_challenges (user_id, expires_at, consumed_at);

CREATE TABLE global_auth_settings (
    singleton_id SMALLINT PRIMARY KEY,
    minimum_password_length SMALLINT NOT NULL DEFAULT 8,
    require_uppercase BOOLEAN NOT NULL DEFAULT TRUE,
    require_lowercase BOOLEAN NOT NULL DEFAULT TRUE,
    require_number BOOLEAN NOT NULL DEFAULT TRUE,
    require_special_character BOOLEAN NOT NULL DEFAULT TRUE,
    password_expiration_days SMALLINT NOT NULL DEFAULT 90,
    failed_attempt_limit SMALLINT NOT NULL DEFAULT 3,
    account_lock_minutes SMALLINT NOT NULL DEFAULT 30,
    invitation_validity_hours SMALLINT NOT NULL DEFAULT 72,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_global_auth_settings_singleton CHECK (singleton_id = 1),
    CONSTRAINT ck_global_auth_settings_lengths CHECK (
        minimum_password_length >= 8
        AND password_expiration_days > 0
        AND failed_attempt_limit = 3
        AND account_lock_minutes = 30
        AND invitation_validity_hours > 0
    )
);

INSERT INTO global_auth_settings (singleton_id) VALUES (1);
