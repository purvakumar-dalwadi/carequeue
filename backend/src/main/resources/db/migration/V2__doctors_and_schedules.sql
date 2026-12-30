CREATE TABLE IF NOT EXISTS specialties (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT
);

CREATE TABLE IF NOT EXISTS doctors (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL UNIQUE REFERENCES users(id),
    specialty_id UUID NOT NULL REFERENCES specialties(id),
    qualification VARCHAR(150),
    consultation_duration_minutes INT NOT NULL DEFAULT 15
        CHECK (consultation_duration_minutes BETWEEN 5 AND 120),
    consultation_fee NUMERIC(10, 2) NOT NULL DEFAULT 0
        CHECK (consultation_fee >= 0),
    default_daily_walk_in_limit INT NOT NULL DEFAULT 20
        CHECK (default_daily_walk_in_limit >= 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS doctor_schedules (
    id UUID PRIMARY KEY,
    doctor_id UUID NOT NULL REFERENCES doctors(id),
    day_of_week SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    effective_from DATE NOT NULL,
    effective_until DATE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CHECK (end_time > start_time),
    CHECK (effective_until IS NULL OR effective_until >= effective_from)
);

CREATE TABLE IF NOT EXISTS doctor_schedule_breaks (
    id UUID PRIMARY KEY,
    schedule_id UUID NOT NULL REFERENCES doctor_schedules(id) ON DELETE CASCADE,
    break_start_time TIME NOT NULL,
    break_end_time TIME NOT NULL,
    label VARCHAR(80),
    CHECK (break_end_time > break_start_time)
);

CREATE TABLE IF NOT EXISTS schedule_exceptions (
    id UUID PRIMARY KEY,
    doctor_id UUID NOT NULL REFERENCES doctors(id),
    exception_date DATE NOT NULL,
    start_time TIME,
    end_time TIME,
    exception_type VARCHAR(30) NOT NULL
        CHECK (exception_type IN ('LEAVE', 'MODIFIED_HOURS', 'EXTRA_SESSION')),
    reason TEXT
);

CREATE TABLE IF NOT EXISTS clinic_holidays (
    id UUID PRIMARY KEY,
    holiday_date DATE NOT NULL UNIQUE,
    description VARCHAR(200) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_doctors_specialty_active ON doctors(specialty_id, active);
CREATE INDEX IF NOT EXISTS idx_doctor_schedules_doctor_day_active ON doctor_schedules(doctor_id, day_of_week, active);
CREATE INDEX IF NOT EXISTS idx_schedule_exceptions_doctor_date ON schedule_exceptions(doctor_id, exception_date);
