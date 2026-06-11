# PMS Onboarding Service

Single-module Spring Boot microservice for PMS vendor onboarding, built with **Java 21** and **Spring Boot 3.4** using Hexagonal Architecture.

## Project Layout

```
src/main/java/com/pms/onboarding/
├── shared/                 # DRY — cross-cutting concerns (one place)
│   ├── dto/ApiResponse.java
│   ├── exception/          # GlobalExceptionHandler, BusinessException
│   └── logging/LoggingAspect.java
├── domain/                 # Pure business model + ports (no Spring/JPA)
│   ├── model/
│   ├── enums/
│   └── port/in|out/
├── application/              # Use-case orchestration
│   ├── dto/
│   ├── mapper/
│   └── service/
├── adapter/in/web/         # REST controllers (depend on port interfaces)
└── infrastructure/         # JPA adapters, file storage
    ├── persistence/
    └── storage/
```

## SOLID & DRY

| Principle | How it is applied |
|-----------|-------------------|
| **S** | Each service owns one capability (`OnboardingService`, `ConnectionTestService`, `OnboardingLookupService`) |
| **O** | New integrations added via new outbound adapters without changing domain |
| **L** | Repository adapters are interchangeable implementations of ports |
| **I** | Narrow use-case interfaces per feature (`OnboardingUseCase`, `FieldMappingUseCase`) |
| **D** | Controllers → use-case interfaces → ports; no direct JPA in application layer |
| **DRY** | `OnboardingLookupService` centralises ID resolution; `ApiResponse` + exception handler in `shared/` |

## Quick Start

```bash
mvn clean install
mvn spring-boot:run
```

Requires **JDK 21** and a running PostgreSQL instance.

## API Endpoints

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/v1/onboardings` | Create onboarding |
| GET | `/api/v1/onboardings/{id}` | Get onboarding details |
| PUT | `/api/v1/onboardings/{id}/basic-info` | Update basic info |
| POST | `/api/v1/onboardings/pull/add` | Add pull connection config |
| PUT | `/api/v1/onboardings/pull/update` | Update pull connection config |
| POST | `/api/v1/onboardings/{id}/pull/test` | Test pull connection |
| POST | `/api/v1/onboardings/webhook/test` | Test webhook |
| POST | `/api/v1/onboardings/ftp/test` | Test FTP/SFTP |
| POST | `/api/v1/onboardings/{id}/sample-file?type=input\|output` | Upload sample file |
| GET | `/api/v1/onboardings/{id}/mapping` | Get field mappings |
| PUT | `/api/v1/onboardings/{id}/mapping` | Update field mappings |
