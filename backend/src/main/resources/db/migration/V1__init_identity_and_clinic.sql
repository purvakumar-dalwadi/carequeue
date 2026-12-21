CREATE TABLE IF NOT EXISTS roles (
    id SMALLSERIAL PRIMARY KEY,
    name VARCHAR(30) NOT NULL UNIQUE
);

INSERT INTO roles (name) VALUES
    ('ADMIN'),
    ('DOCTOR'),
    ('RECEPTIONIST'),
    ('PATIENT')
ON CONFLICT (name) DO NOTHING;

CREATE TABLE IF NOT EXISTS users (
    id UUID PRIMARY KEY,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    phone VARCHAR(25)
        CHECK (phone IS NULL OR phone ~ '^\+?[1-9][0-9]{6,14}$'),
    password_hash VARCHAR(255) NOT NULL,
    account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (account_status IN ('ACTIVE', 'SUSPENDED', 'INACTIVE')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS user_roles (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id SMALLINT NOT NULL REFERENCES roles(id),
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE IF NOT EXISTS oauth_accounts (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider VARCHAR(40) NOT NULL,
    provider_subject VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (provider, provider_subject)
);

CREATE TABLE IF NOT EXISTS refresh_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    token_family_id UUID NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    replaced_by_token_id UUID REFERENCES refresh_tokens(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_used_at TIMESTAMPTZ,
    created_ip VARCHAR(64),
    user_agent VARCHAR(512)
);

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_user ON refresh_tokens(user_id);
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_family ON refresh_tokens(token_family_id);

CREATE TABLE IF NOT EXISTS clinic (
    id SMALLINT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    name VARCHAR(150) NOT NULL,
    address TEXT,
    contact_number VARCHAR(30)
        CHECK (contact_number IS NULL OR contact_number ~ '^\+?[1-9][0-9]{6,14}$'),
    email VARCHAR(255),
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    working_hours_json JSONB NOT NULL DEFAULT '{"mon_sat":"09:00-20:00"}'::jsonb,
    slot_hold_duration_minutes INT NOT NULL DEFAULT 10 CHECK (slot_hold_duration_minutes > 0),
    early_check_in_minutes INT NOT NULL DEFAULT 30 CHECK (early_check_in_minutes >= 0),
    late_check_in_grace_minutes INT NOT NULL DEFAULT 15 CHECK (late_check_in_grace_minutes >= 0),
    default_max_walk_ins_per_day INT NOT NULL DEFAULT 20 CHECK (default_max_walk_ins_per_day >= 0),
    online_payment_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    pay_at_clinic_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    cancellation_cutoff_hours INT NOT NULL DEFAULT 2 CHECK (cancellation_cutoff_hours >= 0),
    walk_in_aging_threshold_minutes INT NOT NULL DEFAULT 30 CHECK (walk_in_aging_threshold_minutes BETWEEN 5 AND 240),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO clinic (id, name, timezone)
VALUES (1, 'CareQueue Outpatient Clinic', 'Asia/Kolkata')
ON CONFLICT (id) DO NOTHING;
