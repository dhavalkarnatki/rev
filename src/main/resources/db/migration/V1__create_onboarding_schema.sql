CREATE TABLE onboarding (
    id              UUID PRIMARY KEY,
    onboarding_code VARCHAR(20)  NOT NULL UNIQUE,
    customer_name   VARCHAR(255),
    vendor_name     VARCHAR(255),
    assigned_user   VARCHAR(255),
    go_live_date    DATE,
    status          VARCHAR(50)  NOT NULL,
    description     TEXT,
    created_by      VARCHAR(255),
    created_at      TIMESTAMP    NOT NULL,
    updated_at      TIMESTAMP    NOT NULL
);

CREATE TABLE connection_config (
    id              UUID PRIMARY KEY,
    onboarding_id   UUID         NOT NULL REFERENCES onboarding(id),
    connection_type VARCHAR(20),
    auth_type       VARCHAR(50),
    endpoint_url    TEXT,
    status          VARCHAR(50),
    created_at      TIMESTAMP    NOT NULL
);

CREATE TABLE api_connection (
    id                  UUID PRIMARY KEY,
    connection_id       UUID NOT NULL REFERENCES connection_config(id),
    username            VARCHAR(255),
    encrypted_password  TEXT,
    headers             JSONB
);

CREATE TABLE webhook_config (
    id                  UUID PRIMARY KEY,
    onboarding_id       UUID NOT NULL REFERENCES onboarding(id),
    webhook_url         TEXT,
    auth_method         VARCHAR(50),
    username            VARCHAR(255),
    encrypted_password  TEXT
);

CREATE TABLE ftp_config (
    id                  UUID PRIMARY KEY,
    onboarding_id       UUID NOT NULL REFERENCES onboarding(id),
    host                VARCHAR(255),
    port                INTEGER,
    username            VARCHAR(255),
    encrypted_password  TEXT,
    folder_path         TEXT,
    file_format         VARCHAR(50),
    frequency           VARCHAR(50)
);

CREATE TABLE data_config (
    id                  UUID PRIMARY KEY,
    onboarding_id       UUID    NOT NULL REFERENCES onboarding(id),
    frequency           VARCHAR(50),
    historical_required BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE uploaded_file (
    id              UUID PRIMARY KEY,
    onboarding_id   UUID         NOT NULL REFERENCES onboarding(id),
    file_name       VARCHAR(255) NOT NULL,
    file_type       VARCHAR(20),
    storage_path    TEXT,
    uploaded_at     TIMESTAMP    NOT NULL
);

CREATE TABLE field_mapping (
    id              UUID PRIMARY KEY,
    onboarding_id   UUID         NOT NULL REFERENCES onboarding(id),
    input_field     VARCHAR(255) NOT NULL,
    output_field    VARCHAR(255) NOT NULL,
    confidence      NUMERIC(5, 2),
    source          VARCHAR(50),
    created_at      TIMESTAMP    NOT NULL,
    updated_at      TIMESTAMP    NOT NULL
);

CREATE TABLE processing_job (
    id                  UUID PRIMARY KEY,
    onboarding_id       UUID   NOT NULL REFERENCES onboarding(id),
    job_type            VARCHAR(50),
    status              VARCHAR(50),
    records_processed   BIGINT NOT NULL DEFAULT 0,
    error_count         BIGINT NOT NULL DEFAULT 0,
    started_at          TIMESTAMP,
    completed_at        TIMESTAMP
);
CREATE INDEX idx_onboarding_status ON onboarding(status);
CREATE INDEX idx_connection_config_onboarding ON connection_config(onboarding_id);
CREATE INDEX idx_field_mapping_onboarding ON field_mapping(onboarding_id);
CREATE INDEX idx_uploaded_file_onboarding ON uploaded_file(onboarding_id);
