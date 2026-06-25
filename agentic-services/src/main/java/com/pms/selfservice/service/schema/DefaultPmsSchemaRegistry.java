package com.pms.selfservice.service.schema;

import com.pms.selfservice.domain.enums.*;
import com.pms.selfservice.domain.model.FormField;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Default registry that provides form schemas for ALL known PMS types in one place.
 * <p>
 * To add a new PMS type:
 * 1. Add the value to {@link PmsType} enum.
 * 2. Add a record to the switch in {@link #getSupportedConnectivityMethods(PmsType)}.
 * 3. Optionally override extra fields in {@link #pmsSpecificFields(PmsType)}.
 * <p>
 * No other class needs to change.
 */
@Component
public class DefaultPmsSchemaRegistry {

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    public List<ConnectivityMethod> getSupportedConnectivityMethods(PmsType type) {
        return switch (type) {
            case OPERA_CLOUD     -> List.of(ConnectivityMethod.API_PULL, ConnectivityMethod.API_PUSH);
            case OPERA_ON_PREM   -> List.of(ConnectivityMethod.SFTP, ConnectivityMethod.API_PULL);
            case MEWS            -> List.of(ConnectivityMethod.API_PULL, ConnectivityMethod.API_PUSH);
            case APALEO          -> List.of(ConnectivityMethod.API_PULL, ConnectivityMethod.API_PUSH);
            case PROTEL_AIR      -> List.of(ConnectivityMethod.API_PULL, ConnectivityMethod.SFTP);
            case CLOUDBEDS       -> List.of(ConnectivityMethod.API_PULL, ConnectivityMethod.API_PUSH);
            case CLOCK_PMS       -> List.of(ConnectivityMethod.API_PULL);
            case STAYNTOUCH      -> List.of(ConnectivityMethod.API_PULL, ConnectivityMethod.API_PUSH);
            case INFOR_HMS       -> List.of(ConnectivityMethod.SFTP, ConnectivityMethod.API_PULL);
            case ORACLE_OHIP     -> List.of(ConnectivityMethod.API_PULL, ConnectivityMethod.API_PUSH);
            case AGILISYS        -> List.of(ConnectivityMethod.API_PULL, ConnectivityMethod.API_PUSH);
            case CUSTOM          -> List.of(ConnectivityMethod.API_PULL, ConnectivityMethod.API_PUSH, ConnectivityMethod.SFTP);
        };
    }

    public List<FormField> getFields(PmsType type, ConnectivityMethod method) {
        List<FormField> fields = new ArrayList<>();
        fields.addAll(propertyInfoFields());
        fields.addAll(dataConfigFields());
        fields.addAll(connectivityMethodField(getSupportedConnectivityMethods(type)));
        fields.addAll(methodSpecificFields(method));
        fields.addAll(pmsSpecificFields(type));
        fields.add(notesField());
        fields.add(sampleFileField());
        return List.copyOf(fields);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Common field groups
    // ─────────────────────────────────────────────────────────────────────────

    private List<FormField> propertyInfoFields() {
        return List.of(
            field("propertyName",  "Property Name",    FieldType.TEXT,   true,  "PROPERTY_INFO",
                  "Legal name of the property", "e.g. The Grand Hotel", null),
            field("propertyCode",  "Property Code",    FieldType.TEXT,   true,  "PROPERTY_INFO",
                  "Unique short code (max 20 chars, alphanumeric)", "GRAND001", "[A-Za-z0-9_-]{1,20}"),
            field("contactEmail",  "Contact Email",    FieldType.EMAIL,  true,  "PROPERTY_INFO",
                  "Primary technical contact email", "tech@thegrandhotel.com", null),
            field("contactPhone",  "Contact Phone",    FieldType.TEXT,   false, "PROPERTY_INFO",
                  "Optional contact phone number", "+1 555 000 0000", null),
            field("pmsVersion",    "PMS Version",      FieldType.TEXT,   false, "PROPERTY_INFO",
                  "Version/edition of the PMS (e.g. 5.6.1, Cloud 23.4)", null, null)
        );
    }

    private List<FormField> dataConfigFields() {
        return List.of(
            FormField.builder()
                .name("dataTypes").label("Data Types").type(FieldType.MULTI_ENUM).required(true).group("DATA_CONFIG")
                .description("Select all data types to be exchanged")
                .allowedValues(enumNames(DataType.values()))
                .build(),
            FormField.builder()
                .name("inputFormat").label("Input Format").type(FieldType.ENUM).required(true).group("DATA_CONFIG")
                .description("Format of the data received from the PMS")
                .allowedValues(enumNames(InputFormat.values()))
                .build(),
            FormField.builder()
                .name("frequency").label("Sync Frequency").type(FieldType.ENUM).required(true).group("DATA_CONFIG")
                .description("How frequently should data be synchronized?")
                .allowedValues(enumNames(Frequency.values()))
                .build()
        );
    }

    private List<FormField> connectivityMethodField(List<ConnectivityMethod> allowed) {
        return List.of(
            FormField.builder()
                .name("connectivityMethod").label("Connectivity Method").type(FieldType.ENUM).required(true)
                .group("CONNECTIVITY")
                .description("How will data be transferred between the PMS and this system?")
                .allowedValues(allowed.stream().map(ConnectivityMethod::name).collect(Collectors.toList()))
                .build()
        );
    }

    private List<FormField> methodSpecificFields(ConnectivityMethod method) {
        if (method == null) {
            // Return all possible fields with showWhen conditions so the UI can render dynamically
            return Stream.of(apiFields(), sftpFields()).flatMap(List::stream).collect(Collectors.toList());
        }
        return switch (method) {
            case API_PULL, API_PUSH -> apiFields();
            case SFTP               -> sftpFields();
        };
    }

    private List<FormField> apiFields() {
        return List.of(
            field("endpointUrl",       "Endpoint / Base URL",   FieldType.URL,      true,  "CONNECTIVITY",
                  "The base URL of the PMS API", "https://api.mypms.com/v2", null),
            FormField.builder()
                .name("authMethod").label("Authentication Method").type(FieldType.ENUM).required(true)
                .group("AUTH")
                .description("How this system authenticates with the PMS API")
                .allowedValues(List.of("API_KEY","BASIC","BEARER","OAUTH2_CLIENT_CREDENTIALS","NONE"))
                .build(),
            sensitiveField("apiKey",          "API Key",            FieldType.PASSWORD, false, "AUTH",
                  "API key value",  "showWhen", "authMethod=API_KEY"),
            field("apiKeyHeader",      "API Key Header Name",   FieldType.TEXT,     false, "AUTH",
                  "Header name for the API key", "X-Api-Key", null,
                  "authMethod=API_KEY", "X-Api-Key"),
            field("username",          "Username",              FieldType.TEXT,     false, "AUTH",
                  "Username for Basic Auth", null, null,
                  "authMethod=BASIC", null),
            sensitiveField("password", "Password",              FieldType.PASSWORD, false, "AUTH",
                  "Password for Basic Auth", "authMethod=BASIC", null),
            sensitiveField("bearerToken", "Bearer Token",       FieldType.PASSWORD, false, "AUTH",
                  "Bearer token value", "authMethod=BEARER", null),
            field("oauthTokenUrl",     "OAuth2 Token URL",      FieldType.URL,      false, "AUTH",
                  "Token endpoint URL for OAuth2 client credentials", null, null,
                  "authMethod=OAUTH2_CLIENT_CREDENTIALS", null),
            field("oauthClientId",     "OAuth2 Client ID",      FieldType.TEXT,     false, "AUTH",
                  "Client ID", null, null, "authMethod=OAUTH2_CLIENT_CREDENTIALS", null),
            sensitiveField("oauthClientSecret", "OAuth2 Client Secret", FieldType.PASSWORD, false, "AUTH",
                  "Client secret", "authMethod=OAUTH2_CLIENT_CREDENTIALS", null),
            field("oauthScope",        "OAuth2 Scope",          FieldType.TEXT,     false, "AUTH",
                  "Space-separated scopes, if required", null, null,
                  "authMethod=OAUTH2_CLIENT_CREDENTIALS", null),
            field("customHeaders",     "Custom Headers",        FieldType.TEXTAREA, false, "CONNECTIVITY",
                  "One header per line in Key: Value format", "Accept: application/json", null),
            field("queryParams",       "Query Parameters",      FieldType.TEXTAREA, false, "CONNECTIVITY",
                  "One param per line in key=value format", "version=2&locale=en", null)
        );
    }

    private List<FormField> sftpFields() {
        return List.of(
            field("host",              "SFTP Host",             FieldType.HOST,     true,  "SFTP_DETAILS",
                  "Hostname or IP address of the SFTP server", "sftp.mypms.com", null),
            FormField.builder()
                .name("port").label("SFTP Port").type(FieldType.PORT).required(true)
                .group("SFTP_DETAILS").description("SFTP port (default: 22)")
                .defaultValue("22").validationPattern("^[0-9]{1,5}$")
                .build(),
            field("username",          "SFTP Username",         FieldType.TEXT,     true,  "SFTP_DETAILS",
                  "SFTP login username", null, null),
            FormField.builder()
                .name("authMethod").label("SFTP Auth Method").type(FieldType.ENUM).required(true)
                .group("AUTH").description("Authentication method for SFTP")
                .allowedValues(List.of("PASSWORD","SSH_KEY"))
                .build(),
            sensitiveField("password", "SFTP Password",         FieldType.PASSWORD, false, "AUTH",
                  "Password for SFTP login", "authMethod=PASSWORD", null),
            FormField.builder()
                .name("sshPrivateKey").label("SSH Private Key").type(FieldType.TEXTAREA).required(false)
                .group("AUTH").description("PEM-encoded SSH private key (RSA/EC)")
                .showWhen("authMethod=SSH_KEY").sensitive(true)
                .build(),
            field("remoteDirectory",   "Remote Directory",      FieldType.TEXT,     true,  "SFTP_DETAILS",
                  "Remote path where files are deposited", "/data/outbound", null),
            field("filePattern",       "File Pattern",          FieldType.TEXT,     false, "SFTP_DETAILS",
                  "Glob pattern to match files", "*.csv or {code}_*.json", null)
        );
    }

    /** PMS-type-specific extra fields — override to add PMS-specific nuances */
    private List<FormField> pmsSpecificFields(PmsType type) {
        return switch (type) {
            case OPERA_CLOUD -> List.of(
                field("operaCloudTenantId", "Opera Cloud Tenant ID", FieldType.TEXT, true, "CONNECTIVITY",
                    "Your Opera Cloud tenant identifier", null, null)
            );
            case ORACLE_OHIP -> List.of(
                field("ohipGatewayUrl", "OHIP Gateway URL", FieldType.URL, true, "CONNECTIVITY",
                    "Oracle Hospitality Integration Platform gateway URL", null, null)
            );
            case MEWS -> List.of(
                field("mewsClientToken", "Mews Client Token", FieldType.PASSWORD, true, "AUTH",
                    "Mews connector client token", null, null)
            );
            default -> List.of();
        };
    }

    private FormField notesField() {
        return FormField.builder()
            .name("notes").label("Additional Notes").type(FieldType.TEXTAREA)
            .required(false).group("PROPERTY_INFO")
            .description("Any additional context for the onboarding team")
            .build();
    }

    private FormField sampleFileField() {
        return FormField.builder()
            .name("sampleFile").label("Sample Data File").type(FieldType.FILE)
            .required(false).group("DATA_CONFIG")
            .description("Optional sample file (JSON/CSV/TXT, max 5 MB) to help configure field mappings")
            .build();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Field builder helpers
    // ─────────────────────────────────────────────────────────────────────────

    private static FormField field(String name, String label, FieldType type, boolean required,
                                    String group, String desc, String placeholder, String pattern) {
        return FormField.builder()
            .name(name).label(label).type(type).required(required).group(group)
            .description(desc).placeholder(placeholder).validationPattern(pattern)
            .build();
    }

    private static FormField field(String name, String label, FieldType type, boolean required,
                                    String group, String desc, String placeholder, String pattern,
                                    String showWhen, String defaultValue) {
        return FormField.builder()
            .name(name).label(label).type(type).required(required).group(group)
            .description(desc).placeholder(placeholder).validationPattern(pattern)
            .showWhen(showWhen).defaultValue(defaultValue)
            .build();
    }

    private static FormField sensitiveField(String name, String label, FieldType type, boolean required,
                                             String group, String desc, String showWhen, String ignored) {
        return FormField.builder()
            .name(name).label(label).type(type).required(required).group(group)
            .description(desc).showWhen(showWhen).sensitive(true)
            .build();
    }

    private static List<String> enumNames(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).collect(Collectors.toList());
    }
}

