-- Initial baseline migration for CareQueue
CREATE TABLE IF NOT EXISTS clinic_config (
    id BIGSERIAL PRIMARY KEY,
    clinic_name VARCHAR(150) NOT NULL,
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    opening_time TIME NOT NULL DEFAULT '09:00:00',
    closing_time TIME NOT NULL DEFAULT '19:00:00',
    default_slot_duration_minutes INT NOT NULL DEFAULT 15,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO clinic_config (clinic_name)
SELECT 'CareQueue Medical Clinic'
WHERE NOT EXISTS (SELECT 1 FROM clinic_config);
