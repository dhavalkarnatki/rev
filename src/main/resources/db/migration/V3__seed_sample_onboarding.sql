INSERT INTO onboarding (id, onboarding_code, customer_name, vendor_name, assigned_user, go_live_date, status, description, created_by, created_at, updated_at)
VALUES (
    'a1b2c3d4-e5f6-7890-abcd-ef1234567890',
    'ONB-001',
    'Grand Hyatt Tokyo',
    'Oracle Hospitality',
    'user-1',
    '2026-07-01',
    'DRAFT',
    'Sample onboarding for testing',
    'admin',
    NOW(),
    NOW()
);

INSERT INTO connection_config (id, onboarding_id, connection_type, auth_type, endpoint_url, connection_timeout, status, created_at)
VALUES (
    'b2c3d4e5-f6a7-8901-bcde-f12345678901',
    'a1b2c3d4-e5f6-7890-abcd-ef1234567890',
    'API',
    'BASIC',
    'https://httpbin.org/status/401',
    30,
    'CONFIGURED',
    NOW()
);

INSERT INTO api_connection (id, connection_id, username, encrypted_password, headers)
VALUES (
    'c3d4e5f6-a7b8-9012-cdef-123456789012',
    'b2c3d4e5-f6a7-8901-bcde-f12345678901',
    'api-user',
    'enc-abc123',
    '{"additionalProp1": "value"}'::jsonb
);
