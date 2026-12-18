CREATE TABLE barbershops (
    id UUID PRIMARY KEY,
    legal_name VARCHAR(160) NOT NULL,
    cnpj_normalized CHAR(14),
    public_phone VARCHAR(24) NOT NULL,
    public_email VARCHAR(320),
    postal_code CHAR(8) NOT NULL,
    street VARCHAR(180) NOT NULL,
    street_number VARCHAR(32) NOT NULL,
    address_complement VARCHAR(120),
    neighborhood VARCHAR(120) NOT NULL,
    city VARCHAR(120) NOT NULL,
    state_code CHAR(2) NOT NULL,
    timezone VARCHAR(64) NOT NULL DEFAULT 'America/Sao_Paulo',
    public_description VARCHAR(2000),
    whatsapp_phone VARCHAR(24),
    website_url VARCHAR(500),
    instagram_url VARCHAR(500),
    facebook_url VARCHAR(500),
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    created_by UUID NOT NULL REFERENCES users (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_barbershops_cnpj_digits CHECK (
        cnpj_normalized IS NULL OR cnpj_normalized ~ '^[0-9]{14}$'
    ),
    CONSTRAINT ck_barbershops_postal_code CHECK (postal_code ~ '^[0-9]{8}$'),
    CONSTRAINT ck_barbershops_state CHECK (state_code ~ '^[A-Z]{2}$'),
    CONSTRAINT ck_barbershops_status CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED', 'INACTIVE')),
    CONSTRAINT ck_barbershops_email CHECK (public_email IS NULL OR POSITION('@' IN public_email) > 1)
);

CREATE UNIQUE INDEX uq_barbershops_cnpj ON barbershops (cnpj_normalized) WHERE cnpj_normalized IS NOT NULL;
CREATE INDEX ix_barbershops_status_city ON barbershops (status, city, state_code);

CREATE TABLE barbershop_memberships (
    id UUID PRIMARY KEY,
    barbershop_id UUID NOT NULL REFERENCES barbershops (id),
    user_id UUID NOT NULL REFERENCES users (id),
    role_code VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    cpf_ciphertext BYTEA,
    cpf_fingerprint CHAR(64),
    phone_normalized VARCHAR(24) NOT NULL,
    starts_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ends_at TIMESTAMPTZ,
    invited_by UUID NOT NULL REFERENCES users (id),
    ended_by UUID REFERENCES users (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_barbershop_memberships_role CHECK (role_code IN ('GERENTE', 'BARBEIRO')),
    CONSTRAINT ck_barbershop_memberships_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT ck_barbershop_memberships_end CHECK (
        (status = 'ACTIVE' AND ends_at IS NULL AND ended_by IS NULL)
        OR (status = 'INACTIVE' AND ends_at IS NOT NULL)
    ),
    CONSTRAINT ck_barbershop_memberships_manager_cpf CHECK (
        (role_code = 'GERENTE' AND cpf_ciphertext IS NOT NULL AND cpf_fingerprint IS NOT NULL)
        OR (role_code = 'BARBEIRO' AND cpf_ciphertext IS NULL AND cpf_fingerprint IS NULL)
    ),
    CONSTRAINT ck_barbershop_memberships_cpf_fingerprint CHECK (
        cpf_fingerprint IS NULL OR cpf_fingerprint ~ '^[0-9a-f]{64}$'
    )
);

CREATE UNIQUE INDEX uq_barbershop_memberships_active_barber
    ON barbershop_memberships (user_id) WHERE role_code = 'BARBEIRO' AND status = 'ACTIVE';
CREATE UNIQUE INDEX uq_barbershop_memberships_active_manager_per_shop
    ON barbershop_memberships (barbershop_id) WHERE role_code = 'GERENTE' AND status = 'ACTIVE';
CREATE UNIQUE INDEX uq_barbershop_memberships_active_manager_user
    ON barbershop_memberships (user_id) WHERE role_code = 'GERENTE' AND status = 'ACTIVE';
CREATE UNIQUE INDEX uq_barbershop_memberships_active_manager_cpf
    ON barbershop_memberships (cpf_fingerprint)
    WHERE role_code = 'GERENTE' AND status = 'ACTIVE';
CREATE INDEX ix_barbershop_memberships_shop_status ON barbershop_memberships (barbershop_id, status, role_code);
CREATE INDEX ix_barbershop_memberships_user_status ON barbershop_memberships (user_id, status, role_code);

CREATE TABLE barbershop_member_invitations (
    invitation_id UUID PRIMARY KEY REFERENCES invitations (id),
    barbershop_id UUID NOT NULL REFERENCES barbershops (id),
    role_code VARCHAR(16) NOT NULL,
    full_name VARCHAR(160),
    phone_normalized VARCHAR(24),
    cpf_ciphertext BYTEA,
    cpf_fingerprint CHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    accepted_at TIMESTAMPTZ,
    CONSTRAINT ck_barbershop_member_invitations_role CHECK (role_code IN ('GERENTE', 'BARBEIRO')),
    CONSTRAINT ck_barbershop_member_invitations_manager_cpf CHECK (
        (accepted_at IS NOT NULL AND cpf_ciphertext IS NULL AND cpf_fingerprint IS NULL)
        OR (accepted_at IS NULL AND role_code = 'GERENTE'
            AND cpf_ciphertext IS NOT NULL AND cpf_fingerprint IS NOT NULL)
        OR (accepted_at IS NULL AND role_code = 'BARBEIRO'
            AND cpf_ciphertext IS NULL AND cpf_fingerprint IS NULL)
    ),
    CONSTRAINT ck_barbershop_member_invitations_profile CHECK (
        (accepted_at IS NULL AND full_name IS NOT NULL AND phone_normalized IS NOT NULL)
        OR (accepted_at IS NOT NULL AND full_name IS NULL AND phone_normalized IS NULL
            AND cpf_ciphertext IS NULL AND cpf_fingerprint IS NULL)
    ),
    CONSTRAINT ck_barbershop_member_invitations_cpf_fingerprint CHECK (
        cpf_fingerprint IS NULL OR cpf_fingerprint ~ '^[0-9a-f]{64}$'
    )
);

CREATE INDEX ix_barbershop_member_invitations_shop_role
    ON barbershop_member_invitations (barbershop_id, role_code, accepted_at);

ALTER TABLE invitations
    ADD CONSTRAINT fk_invitations_barbershop
    FOREIGN KEY (barbershop_id) REFERENCES barbershops (id);

CREATE TABLE barbershop_professionals (
    id UUID PRIMARY KEY,
    barbershop_id UUID NOT NULL REFERENCES barbershops (id),
    user_id UUID NOT NULL REFERENCES users (id),
    display_name VARCHAR(160) NOT NULL,
    biography VARCHAR(2000),
    photo_url VARCHAR(1000),
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_barbershop_professionals_shop_user UNIQUE (barbershop_id, user_id),
    CONSTRAINT ck_barbershop_professionals_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX ix_barbershop_professionals_shop_status
    ON barbershop_professionals (barbershop_id, status, display_name);
