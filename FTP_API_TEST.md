# FTP API Test Commands

## Test FTP Server Details
- **Host**: ftp.dlptest.com
- **User**: dlpuser
- **Password**: rNrKYTX9g7z3RgJRmxWuGHbeu
- **URL**: ftp://ftp.dlptest.com/
- **Note**: Files stored for 10 minutes before deletion

## Prerequisites
- Application running on `http://localhost:8081`
- Sample onboarding exists: `ONB-0001`

---

## Test 1: Add FTP Connection

Add a new FTP connection configuration for an onboarding.

```bash
curl -X POST http://localhost:8081/api/v1/onboardings/ftp/add \
  -H "Content-Type: application/json" \
  -d '{
    "onboardingId": "ONB-0001",
    "host": "ftp.dlptest.com",
    "port": 21,
    "protocol": "FTP",
    "username": "dlpuser",
    "password": "rNrKYTX9g7z3RgJRmxWuGHbeu",
    "privateKey": null,
    "sslConfig": null,
    "connectionTimeout": 30
  }' | jq .
```

**Expected Response**:
```json
{
  "success": true,
  "data": {
    "connectionId": "uuid-string",
    "onboardingId": "ONB-0001",
    "host": "ftp.dlptest.com",
    "port": 21,
    "protocol": "FTP",
    "status": "CONFIGURED"
  }
}
```

---

## Test 2: Test FTP Connection

Test the stored FTP connection configuration by onboarding ID.

```bash
curl -X POST http://localhost:8081/api/v1/onboardings/ONB-0001/ftp/test \
  -H "Content-Type: application/json" | jq .
```

**Expected Response** (current implementation - placeholder):
```json
{
  "success": true,
  "data": {
    "connectionStatus": "SUCCESS",
    "folderExists": true,
    "readPermission": true,
    "writePermission": false,
    "sampleFilesFound": 25
  }
}
```

---

## Test 3: Add SFTP Connection (SSH Key)

Add an SFTP connection using private key authentication.

```bash
curl -X POST http://localhost:8081/api/v1/onboardings/ftp/add \
  -H "Content-Type: application/json" \
  -d '{
    "onboardingId": "ONB-0001",
    "host": "sftp.example.com",
    "protocol": "SFTP",
    "port": null,
    "username": "sftpuser",
    "password": null,
    "privateKey": "-----BEGIN PRIVATE KEY-----\nMIIEvQIBADANBgkqhkiG9w0BAQEFAASCBKcwggSjAgEAAoIBAQC7VJTUt9Us8cKj\nMzEfYyjiWA4/4ggFC94XwIlCMY+sDthMY+hKU+CL9qm3fgQFHz2zcY52/ykNGAy9\nF/9Yc/1a3f1ZbwWqW8rI1bwKe7e1w0Qb\n-----END PRIVATE KEY-----",
    "sslConfig": null,
    "connectionTimeout": 30
  }' | jq .
```

---

## Test 4: Add FTPS Connection (SSL/TLS)

Add an FTPS connection with SSL configuration.

```bash
curl -X POST http://localhost:8081/api/v1/onboardings/ftp/add \
  -H "Content-Type: application/json" \
  -d '{
    "onboardingId": "ONB-0001",
    "host": "ftps.dlptest.com",
    "port": 21,
    "protocol": "FTPS",
    "username": "dlpuser",
    "password": "rNrKYTX9g7z3RgJRmxWuGHbeu",
    "privateKey": null,
    "sslConfig": {
      "trustStore": "classpath:truststore.jks",
      "trustStorePassword": "changeit",
      "enabledProtocols": "TLSv1.2,TLSv1.3"
    },
    "connectionTimeout": 30
  }' | jq .
```

---

## Test 5: Update FTP Connection

Update an existing FTP connection configuration.

```bash
curl -X PUT http://localhost:8081/api/v1/onboardings/ftp/update \
  -H "Content-Type: application/json" \
  -d '{
    "onboardingId": "ONB-0001",
    "host": "ftp.dlptest.com",
    "port": 21,
    "protocol": "FTP",
    "username": "dlpuser",
    "password": "rNrKYTX9g7z3RgJRmxWuGHbeu",
    "privateKey": null,
    "sslConfig": null,
    "connectionTimeout": 60
  }' | jq .
```

---

## Test 6: Direct FTP Test (without storing config)

Test an FTP connection directly without storing it.

```bash
curl -X POST http://localhost:8081/api/v1/onboardings/ftp/test \
  -H "Content-Type: application/json" \
  -d '{
    "host": "ftp.dlptest.com",
    "port": 21,
    "protocol": "FTP",
    "username": "dlpuser",
    "password": "rNrKYTX9g7z3RgJRmxWuGHbeu",
    "folderPath": "/"
  }' | jq .
```

---

## Test Sequence (Full Flow)

Run these commands in order to test the complete flow:

```bash
# Step 1: Add FTP connection
echo "=== Step 1: Adding FTP connection ==="
curl -X POST http://localhost:8081/api/v1/onboardings/ftp/add \
  -H "Content-Type: application/json" \
  -d '{
    "onboardingId": "ONB-0001",
    "host": "ftp.dlptest.com",
    "port": 21,
    "protocol": "FTP",
    "username": "dlpuser",
    "password": "rNrKYTX9g7z3RgJRmxWuGHbeu",
    "privateKey": null,
    "sslConfig": null,
    "connectionTimeout": 30
  }' | jq .

# Wait a moment
sleep 2

# Step 2: Test the stored FTP connection
echo -e "\n=== Step 2: Testing stored FTP connection ==="
curl -X POST http://localhost:8081/api/v1/onboardings/ONB-0001/ftp/test \
  -H "Content-Type: application/json" | jq .

# Wait a moment
sleep 2

# Step 3: Update the FTP connection
echo -e "\n=== Step 3: Updating FTP connection ==="
curl -X PUT http://localhost:8081/api/v1/onboardings/ftp/update \
  -H "Content-Type: application/json" \
  -d '{
    "onboardingId": "ONB-0001",
    "host": "ftp.dlptest.com",
    "port": 21,
    "protocol": "FTP",
    "username": "dlpuser",
    "password": "rNrKYTX9g7z3RgJRmxWuGHbeu",
    "privateKey": null,
    "sslConfig": null,
    "connectionTimeout": 60
  }' | jq .
```

---

## Notes

### Credential Handling
- Username and password are stored in the database JSON column
- For production, credentials should be encrypted at rest
- Consider using a secrets manager for sensitive data

### Protocol Details

#### FTP (Port 21, default)
- Requires: username, password
- Optional: custom port
- No encryption

#### SFTP (Port 22, default)
- Requires: Either privateKey OR (username + password)
- Recommended for secure file transfer
- Uses SSH

#### FTPS (Port 21, 990, or custom)
- Requires: username, password
- Optional: sslConfig for TLS/SSL settings
- Encrypted FTP over SSL/TLS

### Default Ports
- FTP: 21
- SFTP: 22
- FTPS: 21 (or 990 for implicit SSL)

### Real Connection Testing
The current `testFtp` implementation is a placeholder. To implement real FTP/SFTP/FTPS testing, add:
- **Apache Commons Net** (FTP/FTPS)
- **JSch** (SFTP)

Dependencies to add in `pom.xml`:
```xml
<dependency>
    <groupId>commons-net</groupId>
    <artifactId>commons-net</artifactId>
    <version>3.10.0</version>
</dependency>
<dependency>
    <groupId>com.jcraft</groupId>
    <artifactId>jsch</artifactId>
    <version>0.1.55</version>
</dependency>
```

---

## Error Scenarios

### 1. Duplicate Connection
```bash
# Running Test 1 twice will fail on the second attempt
# Error: "A connection already exists for this onboarding"
```

### 2. Missing Onboarding
```bash
curl -X POST http://localhost:8081/api/v1/onboardings/ftp/add \
  -H "Content-Type: application/json" \
  -d '{"onboardingId": "INVALID", ...}'
# Error: ResourceNotFoundException - "Onboarding not found"
```

### 3. Invalid Credentials for Protocol
```bash
# FTP without username/password
curl -X POST http://localhost:8081/api/v1/onboardings/ftp/add \
  -H "Content-Type: application/json" \
  -d '{
    "onboardingId": "ONB-0002",
    "host": "ftp.dlptest.com",
    "protocol": "FTP",
    "username": null,
    "password": null,
    "connectionTimeout": 30
  }'
# Error: BusinessException - "Username/password is required for FTP/FTPS"
```

### 4. Invalid SFTP Config
```bash
# SFTP without privateKey or password
curl -X POST http://localhost:8081/api/v1/onboardings/ftp/add \
  -H "Content-Type: application/json" \
  -d '{
    "onboardingId": "ONB-0002",
    "host": "sftp.example.com",
    "protocol": "SFTP",
    "username": null,
    "privateKey": null,
    "connectionTimeout": 30
  }'
# Error: BusinessException - "SFTP requires a privateKey or username/password"
```

---

## Quick Reference

| Method | Endpoint | Purpose |
|--------|----------|---------|
| POST | `/api/v1/onboardings/ftp/add` | Add FTP connection |
| PUT | `/api/v1/onboardings/ftp/update` | Update FTP connection |
| POST | `/api/v1/onboardings/{id}/ftp/test` | Test stored FTP connection |
| POST | `/api/v1/onboardings/ftp/test` | Direct FTP test (no store) |

---

## Troubleshooting

If you get connection errors:
1. Ensure the application is running on port 8081
2. Verify network access to ftp.dlptest.com:21
3. Check that credentials are exactly as provided (case-sensitive)
4. Test manually with FileZilla using the provided profile: https://dlptest.com/DLP_Test_FTP_FileZilla.xml
5. Remember: Files on dlptest.com are deleted after 10 minutes


