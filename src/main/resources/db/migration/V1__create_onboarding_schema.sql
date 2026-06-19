CREATE TABLE users (
    id UUID PRIMARY KEY,

    username VARCHAR(100) NOT NULL UNIQUE,

    email VARCHAR(255) NOT NULL UNIQUE,

    password VARCHAR(255) NOT NULL,

    first_name VARCHAR(100),

    last_name VARCHAR(100),

    role VARCHAR(50),

    status VARCHAR(20) DEFAULT 'ACTIVE',

    last_login TIMESTAMP,

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE onboarding (
    id UUID PRIMARY KEY,

    customer_name VARCHAR(255) NOT NULL,

    vendor_name VARCHAR(255) NOT NULL,

    assigned_user_id UUID,

    onboarding_code VARCHAR(20) NOT NULL UNIQUE,

    go_live_date DATE,

    status VARCHAR(50) NOT NULL,

    current_step VARCHAR(50) DEFAULT 'SECTION_A',

    frequency VARCHAR(50),

    historical_required BOOLEAN DEFAULT FALSE,

    historical_sync_duration INTEGER,

    data_types JSONB DEFAULT '[]'::jsonb,

    created_by UUID NOT NULL,

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_onboarding_assigned_user
        FOREIGN KEY (assigned_user_id)
        REFERENCES users(id),

    CONSTRAINT fk_onboarding_created_by
        FOREIGN KEY (created_by)
        REFERENCES users(id)
);

CREATE TABLE connection_config (
    id UUID PRIMARY KEY,

    onboarding_id UUID NOT NULL,

    connection_type VARCHAR(20) NOT NULL,

    connection_config JSON,

    status VARCHAR(50),

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_connection_onboarding
        FOREIGN KEY (onboarding_id)
        REFERENCES onboarding(id)
);

CREATE TABLE uploaded_file (
    id UUID PRIMARY KEY,

    onboarding_id UUID NOT NULL,

    raw_file_name VARCHAR(255) NOT NULL,

    raw_file_type VARCHAR(20) NOT NULL,

    uploaded_by UUID,

    raw_file BYTEA,

    mapping_file BYTEA,

    inbound_file BYTEA,

    CONSTRAINT fk_uploaded_file_onboarding
        FOREIGN KEY (onboarding_id)
        REFERENCES onboarding(id),

    CONSTRAINT fk_uploaded_file_user
        FOREIGN KEY (uploaded_by)
        REFERENCES users(id)
);

CREATE INDEX idx_onboarding_status ON onboarding(status);
CREATE INDEX idx_connection_config_onboarding ON connection_config(onboarding_id);
CREATE INDEX idx_uploaded_file_onboarding ON uploaded_file(onboarding_id);
