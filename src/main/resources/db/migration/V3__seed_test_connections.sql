-- Seed a test onboarding with pre-configured pull connections for each auth type
-- These entries demonstrate how each auth type works with real public APIs.

-- ONB-0002: Pull / NONE auth (JSONPlaceholder)
INSERT INTO onboarding (id, onboarding_code, customer_name, vendor_name, assigned_user_id, go_live_date, status, current_step, created_by, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000020',
    'ONB-0002',
    'Test - Pull (NONE)',
    'JSONPlaceholder',
    '00000000-0000-0000-0000-000000000001',
    '2026-07-01',
    'DRAFT',
    'SECTION_C',
    '00000000-0000-0000-0000-000000000001',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO connection_config (id, onboarding_id, connection_type, connection_config, status, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000021',
    '00000000-0000-0000-0000-000000000020',
    'API',
    '{
        "endpointUrl": "https://jsonplaceholder.typicode.com/posts/1",
        "authType": "NONE",
        "connectionTimeout": 30
    }'::json,
    'CONFIGURED',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

-- ONB-0003: Pull / BASIC auth (httpbin)
INSERT INTO onboarding (id, onboarding_code, customer_name, vendor_name, assigned_user_id, go_live_date, status, current_step, created_by, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000030',
    'ONB-0003',
    'Test - Pull (BASIC)',
    'httpbin.org',
    '00000000-0000-0000-0000-000000000001',
    '2026-07-01',
    'DRAFT',
    'SECTION_C',
    '00000000-0000-0000-0000-000000000001',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO connection_config (id, onboarding_id, connection_type, connection_config, status, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000031',
    '00000000-0000-0000-0000-000000000030',
    'API',
    '{
        "endpointUrl": "https://httpbin.org/basic-auth/user/pass",
        "authType": "BASIC",
        "username": "user",
        "password": "pass",
        "connectionTimeout": 30
    }'::json,
    'CONFIGURED',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

-- ONB-0004: Pull / API_KEY auth (postman-echo)
INSERT INTO onboarding (id, onboarding_code, customer_name, vendor_name, assigned_user_id, go_live_date, status, current_step, created_by, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000040',
    'ONB-0004',
    'Test - Pull (API_KEY)',
    'postman-echo.com',
    '00000000-0000-0000-0000-000000000001',
    '2026-07-01',
    'DRAFT',
    'SECTION_C',
    '00000000-0000-0000-0000-000000000001',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO connection_config (id, onboarding_id, connection_type, connection_config, status, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000041',
    '00000000-0000-0000-0000-000000000040',
    'API',
    '{
        "endpointUrl": "https://postman-echo.com/headers",
        "authType": "API_KEY",
        "apiKey": "demo-test-key",
        "apiKeyHeaderName": "X-Api-Key",
        "connectionTimeout": 30
    }'::json,
    'CONFIGURED',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

-- ONB-0005: Pull / BEARER_TOKEN auth (api.github.com)
INSERT INTO onboarding (id, onboarding_code, customer_name, vendor_name, assigned_user_id, go_live_date, status, current_step, created_by, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000050',
    'ONB-0005',
    'Test - Pull (BEARER_TOKEN)',
    'GitHub API',
    '00000000-0000-0000-0000-000000000001',
    '2026-07-01',
    'DRAFT',
    'SECTION_C',
    '00000000-0000-0000-0000-000000000001',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO connection_config (id, onboarding_id, connection_type, connection_config, status, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000051',
    '00000000-0000-0000-0000-000000000050',
    'API',
    '{
        "endpointUrl": "https://api.github.com/user",
        "authType": "BEARER_TOKEN",
        "bearerToken": "your-github-token-here",
        "bearerTokenType": "OAuth2",
        "connectionTimeout": 30
    }'::json,
    'CONFIGURED',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

-- ONB-0006: Pull / CUSTOM_SIGNATURE auth (postman-echo)
INSERT INTO onboarding (id, onboarding_code, customer_name, vendor_name, assigned_user_id, go_live_date, status, current_step, created_by, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000060',
    'ONB-0006',
    'Test - Pull (CUSTOM_SIGNATURE)',
    'postman-echo.com',
    '00000000-0000-0000-0000-000000000001',
    '2026-07-01',
    'DRAFT',
    'SECTION_C',
    '00000000-0000-0000-0000-000000000001',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO connection_config (id, onboarding_id, connection_type, connection_config, status, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000061',
    '00000000-0000-0000-0000-000000000060',
    'API',
    '{
        "endpointUrl": "https://postman-echo.com/headers",
        "authType": "CUSTOM_SIGNATURE",
        "signatureAccessKey": "test-client-id",
        "signatureSecretKey": "test-secret-key",
        "signatureAlgorithm": "HMAC-SHA256",
        "connectionTimeout": 30
    }'::json,
    'CONFIGURED',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

-- ONB-0007: Pull / NONE auth (GitHub public repo - no auth needed)
INSERT INTO onboarding (id, onboarding_code, customer_name, vendor_name, assigned_user_id, go_live_date, status, current_step, created_by, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000070',
    'ONB-0007',
    'Test - Pull (NONE - GitHub)',
    'GitHub API',
    '00000000-0000-0000-0000-000000000001',
    '2026-07-01',
    'DRAFT',
    'SECTION_C',
    '00000000-0000-0000-0000-000000000001',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO connection_config (id, onboarding_id, connection_type, connection_config, status, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000071',
    '00000000-0000-0000-0000-000000000070',
    'API',
    '{
        "endpointUrl": "https://api.github.com/repos/opencode-ai/opencode",
        "authType": "NONE",
        "connectionTimeout": 30
    }'::json,
    'CONFIGURED',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

-- ONB-0008: FTP (test.rebex.net)
INSERT INTO onboarding (id, onboarding_code, customer_name, vendor_name, assigned_user_id, go_live_date, status, current_step, created_by, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000080',
    'ONB-0008',
    'Test - FTP',
    'test.rebex.net',
    '00000000-0000-0000-0000-000000000001',
    '2026-07-01',
    'DRAFT',
    'SECTION_C',
    '00000000-0000-0000-0000-000000000001',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO connection_config (id, onboarding_id, connection_type, connection_config, status, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000081',
    '00000000-0000-0000-0000-000000000080',
    'FTP',
    '{
        "host": "test.rebex.net",
        "port": 21,
        "protocol": "FTP",
        "username": "demo",
        "password": "password",
        "folderPath": "/",
        "connectionTimeout": 30
    }'::json,
    'CONFIGURED',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

-- ONB-0009: SFTP (test.rebex.net)
INSERT INTO onboarding (id, onboarding_code, customer_name, vendor_name, assigned_user_id, go_live_date, status, current_step, created_by, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000090',
    'ONB-0009',
    'Test - SFTP',
    'test.rebex.net',
    '00000000-0000-0000-0000-000000000001',
    '2026-07-01',
    'DRAFT',
    'SECTION_C',
    '00000000-0000-0000-0000-000000000001',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO connection_config (id, onboarding_id, connection_type, connection_config, status, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000091',
    '00000000-0000-0000-0000-000000000090',
    'FTP',
    '{
        "host": "test.rebex.net",
        "port": 22,
        "protocol": "SFTP",
        "username": "demo",
        "password": "password",
        "folderPath": "/",
        "connectionTimeout": 30
    }'::json,
    'CONFIGURED',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

-- ONB-0010: SFTP (demo.wftpserver.com)
INSERT INTO onboarding (id, onboarding_code, customer_name, vendor_name, assigned_user_id, go_live_date, status, current_step, created_by, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000100',
    'ONB-0010',
    'Test - SFTP (alt)',
    'demo.wftpserver.com',
    '00000000-0000-0000-0000-000000000001',
    '2026-07-01',
    'DRAFT',
    'SECTION_C',
    '00000000-0000-0000-0000-000000000001',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO connection_config (id, onboarding_id, connection_type, connection_config, status, created_at, updated_at)
VALUES (
    '00000000-0000-0000-0000-000000000101',
    '00000000-0000-0000-0000-000000000100',
    'FTP',
    '{
        "host": "demo.wftpserver.com",
        "port": 2222,
        "protocol": "SFTP",
        "username": "demo",
        "password": "demo",
        "folderPath": "/",
        "connectionTimeout": 30
    }'::json,
    'CONFIGURED',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);
