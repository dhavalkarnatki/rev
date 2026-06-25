# PMS Self-Service UI — Onboarding Automation Backend

Production-grade Spring Boot 3 backend for the **PMS Onboarding Automation** EPIC.  
Reduces onboarding time from 13–36 days to 3–8 days, with engineer effort < 30 min per property.

---

## Tech Stack

| Component        | Choice                                     |
|------------------|--------------------------------------------|
| Java             | 17                                         |
| Framework        | Spring Boot 3.2.5 (Web, Validation, Actuator) |
| Build            | Maven                                      |
| HTTP Client      | Spring `RestClient` (Spring 6.1)           |
| SFTP             | JSch 0.1.55                                |
| AI               | Google Gemini REST API (no extra SDK)      |
| Jira             | Jira REST API v2                           |
| Logging          | SLF4J + Logback                            |
| Code-gen         | Lombok                                     |
| Tests            | JUnit 5 + Mockito + MockMvc                |

---

## Architecture

```
controller/          ← REST endpoints (PmsCatalogController, OnboardingController)
service/             ← Business logic, orchestration
  schema/            ← PMS schema registry (configuration-driven, one place to change)
  connectivity/      ← Strategy pattern for API_PULL / API_PUSH / SFTP testing
  repository/        ← In-memory store (swap with JPA/Mongo for production)
integration/
  ai/                ← Gemini REST adapter + 5 pre-AI tools
    tools/           ← SampleProfiler, ConnectivityReadiness, JiraPayload, MappingHint, Xslt
  jira/              ← JiraPublisher (real + stub)
domain/
  enums/             ← PmsType, ConnectivityMethod, AuthMethod, InputFormat, DataType, Frequency
  model/             ← ConnectivityConfig, OnboardingSubmissionRequest, AgentContext, ...
  dto/               ← Java 17 records: ApiResponse, FormSchemaResponse, SubmissionResponse, ...
validation/          ← Domain-level business rules (beyond Bean Validation)
config/              ← @ConfigurationProperties for Gemini, Jira, file upload
util/                ← MaskingUtils, FileValidationUtils
```

---

## Setup & Run

### Prerequisites
- Java 17+
- Maven 3.8+

### 1. Clone / Open Project
```
cd "New Self Service UI"
```

### 2. Configure Secrets (environment variables)
```bash
# Required for Gemini AI analysis
export GOOGLE_AI_API_KEY=your_gemini_api_key

# Optional: override Gemini model
export GOOGLE_AI_MODEL=gemini-1.5-pro

# Required for real Jira ticket creation
export JIRA_ENABLED=true
export JIRA_BASE_URL=https://your-org.atlassian.net
export JIRA_USERNAME=your-email@example.com
export JIRA_API_TOKEN=your_jira_api_token
export JIRA_PROJECT_KEY=INT
```

> **Without env vars:** The application starts cleanly with stub AI and stub Jira — fully functional for development/testing.

### 3. Run
```bash
mvn spring-boot:run
```
Or build the fat JAR:
```bash
mvn package -DskipTests
java -jar target/self-service-ui-1.0.0-SNAPSHOT.jar
```

### 4. Health check
```
GET http://localhost:8080/actuator/health
```

---

## API Reference

### A — PMS Catalog

#### List all PMS types
```bash
curl -s http://localhost:8080/api/pms/types | jq .
```

Response:
```json
{
  "success": true,
  "message": "Retrieved 11 PMS types",
  "data": [
    { "type": "MEWS", "displayName": "Mews", "description": "...", "supportedConnectivityMethods": ["API_PULL", "API_PUSH"] }
  ]
}
```

#### Get dynamic form schema (all fields)
```bash
curl -s "http://localhost:8080/api/pms/types/MEWS/form-schema" | jq .
```

#### Get form schema filtered by connectivity method
```bash
curl -s "http://localhost:8080/api/pms/types/OPERA_ON_PREM/form-schema?method=SFTP" | jq .
```

---

### B — Onboarding Submissions

#### Create submission (JSON body)
```bash
curl -s -X POST http://localhost:8080/api/onboarding/submissions \
  -H "Content-Type: application/json" \
  -d '{
    "propertyName": "The Grand Hotel",
    "propertyCode": "GRAND001",
    "contactEmail": "tech@grandhotel.com",
    "pmsType": "MEWS",
    "pmsVersion": "23.4",
    "connectivityConfig": {
      "method": "API_PULL",
      "endpointUrl": "https://api.mews.com/api/v1",
      "authMethod": "BEARER",
      "bearerToken": "YOUR_TOKEN",
      "inputFormat": "JSON",
      "dataTypes": ["RESERVATION", "GUEST"],
      "frequency": "DAILY"
    },
    "notes": "New property onboarding"
  }' | jq .
```

Response:
```json
{
  "success": true,
  "message": "Submission created",
  "data": {
    "submissionId": "f3a2b1c0-...",
    "propertyName": "The Grand Hotel",
    "pmsType": "MEWS",
    "status": "JIRA_CREATED",
    "jiraTicketKey": "INT-STUB",
    "nextSteps": ["Jira ticket created: INT-STUB", "Run connection test..."]
  }
}
```

#### Create submission with sample file (multipart)
```bash
curl -s -X POST http://localhost:8080/api/onboarding/submissions \
  -F 'submission={"propertyName":"The Grand Hotel","propertyCode":"GRAND001","contactEmail":"tech@hotel.com","pmsType":"OPERA_CLOUD","connectivityConfig":{"method":"SFTP","host":"sftp.opera.com","port":22,"username":"opera_user","authMethod":"PASSWORD","password":"secret","remoteDirectory":"/outbound","inputFormat":"CSV","dataTypes":["RESERVATION"],"frequency":"DAILY"}};type=application/json' \
  -F 'sampleFile=@sample_reservations.csv' | jq .
```

#### List all submissions
```bash
curl -s http://localhost:8080/api/onboarding/submissions | jq .
```

#### Get submission by ID
```bash
curl -s http://localhost:8080/api/onboarding/submissions/{submissionId} | jq .
```

---

### C — Connection Test

#### Test API_PULL connection (Bearer)
```bash
curl -s -X POST http://localhost:8080/api/onboarding/test-connection \
  -H "Content-Type: application/json" \
  -d '{
    "method": "API_PULL",
    "endpointUrl": "https://api.mews.com/api/v1",
    "authMethod": "BEARER",
    "bearerToken": "YOUR_MEWS_TOKEN"
  }' | jq .
```

#### Test SFTP connection
```bash
curl -s -X POST http://localhost:8080/api/onboarding/test-connection \
  -H "Content-Type: application/json" \
  -d '{
    "method": "SFTP",
    "host": "sftp.example.com",
    "port": 22,
    "authMethod": "PASSWORD",
    "username": "sftp_user",
    "password": "mypassword",
    "remoteDirectory": "/data/outbound"
  }' | jq .
```

#### Test API_PULL with API Key
```bash
curl -s -X POST http://localhost:8080/api/onboarding/test-connection \
  -H "Content-Type: application/json" \
  -d '{
    "method": "API_PULL",
    "endpointUrl": "https://api.cloudbeds.com/api/v1.1",
    "authMethod": "API_KEY",
    "apiKey": "YOUR_KEY",
    "apiKeyHeader": "X-Api-Key"
  }' | jq .
```

Connection test response:
```json
{
  "data": {
    "connected": true,
    "method": "API_PULL",
    "message": "Connection successful (HTTP 200 OK)",
    "latencyMs": 143,
    "diagnostics": ["URL format: valid", "Auth: BEARER", "HTTP HEAD → 200 OK"]
  }
}
```

---

### D — AI Analysis

#### Trigger AI analysis for a submission (no file)
```bash
curl -s -X POST "http://localhost:8080/api/onboarding/ai/analyze/{submissionId}" \
  -H "Content-Type: application/json" | jq .
```

#### Trigger AI analysis with a sample file
```bash
curl -s -X POST "http://localhost:8080/api/onboarding/ai/analyze/{submissionId}" \
  -F "sampleFile=@reservations.json" | jq .
```

AI analysis response:
```json
{
  "data": {
    "submissionId": "f3a2b1c0-...",
    "summary": "The Grand Hotel is onboarding Mews PMS via API_PULL...",
    "identifiedFields": ["Id", "StartUtc", "EndUtc", "CustomerId", "TotalAmount"],
    "mappingHints": [
      { "sourceField": "Id", "targetField": "booking.id", "confidence": 0.99, "notes": "Mews GUID" }
    ],
    "validationWarnings": [],
    "jiraDraft": {
      "summary": "[Onboarding] The Grand Hotel — Mews (API_PULL, JSON)",
      "description": "...",
      "priority": "Medium"
    },
    "transformationHints": ["Normalise dates to ISO 8601 UTC", "Flatten nested TotalAmount object"],
    "recommendedNextSteps": ["1. Validate mapping config", "2. Run integration test", "..."],
    "aiEnhanced": true,
    "processingTimeMs": 1823
  }
}
```

> **Note:** If `GOOGLE_AI_API_KEY` is not set, `aiEnhanced` will be `false` and the stub response is returned with actionable guidance to configure the key.

---

## Adding a New PMS Type

Only **2 steps** required — no changes to controllers, services, or tests:

1. Add enum value to `PmsType.java`:
```java
GALAXY_PMS("Galaxy PMS", "Galaxy Hotel Suite by Springer-Miller");
```

2. Add the supported methods entry to `DefaultPmsSchemaRegistry.getSupportedConnectivityMethods()`:
```java
case GALAXY_PMS -> List.of(ConnectivityMethod.API_PULL, ConnectivityMethod.SFTP);
```

Optionally add PMS-specific extra fields in `pmsSpecificFields()` switch block.

---

## Configuration Reference

| Property                        | Env Var                | Default                                      | Description                     |
|---------------------------------|------------------------|----------------------------------------------|---------------------------------|
| `google.ai.api-key`             | `GOOGLE_AI_API_KEY`    | *(empty — stub mode)*                        | Gemini API key                  |
| `google.ai.model`               | `GOOGLE_AI_MODEL`      | `gemini-1.5-pro`                             | Gemini model name               |
| `google.ai.timeout-seconds`     | `GOOGLE_AI_TIMEOUT`    | `30`                                         | HTTP timeout for AI calls       |
| `google.ai.max-retries`         | `GOOGLE_AI_MAX_RETRIES`| `2`                                          | Max retry attempts for AI calls |
| `jira.enabled`                  | `JIRA_ENABLED`         | `false`                                      | Enable real Jira integration    |
| `jira.base-url`                 | `JIRA_BASE_URL`        | *(empty)*                                    | Jira instance base URL          |
| `jira.username`                 | `JIRA_USERNAME`        | *(empty)*                                    | Jira account email              |
| `jira.api-token`                | `JIRA_API_TOKEN`       | *(empty)*                                    | Jira API token                  |
| `jira.project-key`              | `JIRA_PROJECT_KEY`     | `INT`                                        | Jira project key                |
| `onboarding.file-upload.max-size-mb` | `FILE_MAX_SIZE_MB` | `5`                                     | Max sample file size (MB)       |
| `server.port`                   | —                      | `8080`                                       | HTTP port                       |

---

## Security Notes

- **No secrets in logs** — `MaskingUtils` sanitizes all log entries
- **No stack traces** in API responses — `GlobalExceptionHandler` returns structured errors only
- **File upload validation** — checks size, extension, and content-type; prevents path traversal
- **Secrets from env vars only** — no hardcoded credentials anywhere
- **Port/URL validation** — all inputs validated at Bean Validation + domain validation layers

---

## Test Results

```
Tests run: 20, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

| Test Class                        | Tests | Coverage Area                              |
|-----------------------------------|-------|--------------------------------------------|
| `SelfServiceApplicationTests`     | 1     | Full Spring context startup                |
| `PmsCatalogControllerTest`        | 6     | Form schema, type listing, error handling  |
| `OnboardingControllerTest`        | 5     | Submission creation, connection test, 404  |
| `ConnectionTestServiceTest`       | 3     | Strategy routing, missing method handling  |
| `OnboardingSubmissionServiceTest` | 5     | Submit, find, validate, Jira integration   |

