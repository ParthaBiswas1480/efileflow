CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    full_name VARCHAR(100) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN', 'OFFICER', 'CLERK')),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE SEQUENCE file_tracking_seq START 1;

CREATE TABLE government_files (
    id BIGSERIAL PRIMARY KEY,
    tracking_id VARCHAR(20) NOT NULL UNIQUE,
    subject VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    status VARCHAR(20) NOT NULL
        CHECK (status IN ('SUBMITTED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'RETURNED')),
    created_by BIGINT NOT NULL REFERENCES users (id),
    assigned_officer_id BIGINT REFERENCES users (id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_files_status ON government_files (status);
CREATE INDEX idx_files_created_by ON government_files (created_by);

CREATE TABLE file_history (
    id BIGSERIAL PRIMARY KEY,
    file_id BIGINT NOT NULL REFERENCES government_files (id),
    performed_by BIGINT NOT NULL REFERENCES users (id),
    action VARCHAR(30) NOT NULL,
    previous_status VARCHAR(20),
    new_status VARCHAR(20) NOT NULL,
    remarks VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_history_file_id ON file_history (file_id);