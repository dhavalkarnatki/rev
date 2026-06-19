INSERT INTO users (id, username, email, password, first_name, last_name, role, status, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000001',
    'admin',
    'admin@example.com',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
    'System',
    'Admin',
    'ADMIN',
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO onboarding (id, onboarding_code, customer_name, vendor_name, assigned_user_id, go_live_date, status, current_step, created_by, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000010',
    'ONB-0001',
    'Grand Hyatt Tokyo',
    'Oracle Hospitality',
    '00000000-0000-0000-0000-000000000001',
    '2026-07-01',
    'DRAFT',
    'SECTION_A',
    '00000000-0000-0000-0000-000000000001',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);
