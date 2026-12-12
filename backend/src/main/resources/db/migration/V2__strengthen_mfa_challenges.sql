ALTER TABLE mfa_login_challenges
    ADD COLUMN failed_attempts SMALLINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_mfa_login_challenges_attempts CHECK (failed_attempts BETWEEN 0 AND 3);

ALTER TABLE recovery_codes
    ADD COLUMN revoked_at TIMESTAMPTZ;

CREATE INDEX ix_recovery_codes_current_generation
    ON recovery_codes (user_id, generation_id, revoked_at, used_at);
