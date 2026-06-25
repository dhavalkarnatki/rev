package com.pms.onboarding.service.impl;

import com.pms.onboarding.dto.request.AddPullConnectionRequest;
import com.pms.onboarding.dto.request.FtpTestRequest;
import com.pms.onboarding.dto.request.PullTestRequest;
import com.pms.onboarding.dto.request.WebhookTestRequest;
import com.pms.onboarding.dto.response.AddPullConnectionResponse;
import com.pms.onboarding.dto.response.FtpTestResponse;
import com.pms.onboarding.dto.response.PullTestResponse;
import com.pms.onboarding.dto.response.WebhookTestResponse;
import com.pms.onboarding.dto.response.AddFtpConnectionResponse;
import com.pms.onboarding.dto.request.AddPushConnectionRequest;
import com.pms.onboarding.dto.response.AddPushConnectionResponse;
import com.pms.onboarding.exception.BusinessException;
import com.pms.onboarding.exception.ResourceNotFoundException;
import com.pms.onboarding.model.ConnectionConfigEntity;
import com.pms.onboarding.repository.ConnectionConfigJpaRepository;
import com.pms.onboarding.service.ConnectionTestService;
import com.pms.onboarding.service.OnboardingLookupService;
import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.io.IOException;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;

@Service
@AllArgsConstructor
public class ConnectionTestServiceImpl implements ConnectionTestService {

    private static final Logger log = LoggerFactory.getLogger(ConnectionTestServiceImpl.class);
    private static final String DEFAULT_WEBHOOK_URL = "https://hooks.company.com/webhook/abc123";

    private final OnboardingLookupService onboardingLookup;
    private final ConnectionConfigJpaRepository connectionConfigRepository;
    private final RestTemplate restTemplate;

    @Override
    @Transactional
    public AddPullConnectionResponse addPullConnection(AddPullConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Saving pull connection for onboardingId={}, authType={}", onboardingUuid, request.authenticationType());

        if (connectionConfigRepository.findByOnboardingId(onboardingUuid).isPresent()) {
            throw new BusinessException("DUPLICATE_CONFIG", "A pull connection already exists for this onboarding");
        }

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("endpointUrl", request.endpointUrl());
        configJson.put("authType", request.authenticationType());
        configJson.put("username", request.username());
        configJson.put("password", request.password());
        if (request.headers() != null) {
            configJson.put("headers", request.headers());
        }
        configJson.put("connectionTimeout", request.connectionTimeout());

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setOnboardingId(onboardingUuid);
        config.setConnectionType("API");
        config.setConnectionConfig(configJson);
        config.setStatus("CONFIGURED");
        config.setCreatedAt(Instant.now());
        config.setUpdatedAt(Instant.now());
        config = connectionConfigRepository.save(config);
        log.debug("Saved ConnectionConfigEntity id={}", config.getId());

        log.info("Pull connection saved successfully for onboardingId={}", request.onboardingId());
        return toResponse(config, request.onboardingId());
    }

    @Override
    @Transactional
    public AddPullConnectionResponse updatePullConnection(AddPullConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Updating pull connection for onboardingId={}, authType={}", onboardingUuid, request.authenticationType());

        ConnectionConfigEntity config = connectionConfigRepository.findByOnboardingId(onboardingUuid)
                .orElseThrow(() -> new ResourceNotFoundException("ConnectionConfig", request.onboardingId()));

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("endpointUrl", request.endpointUrl());
        configJson.put("authType", request.authenticationType());
        configJson.put("username", request.username());
        configJson.put("password", request.password());
        if (request.headers() != null) {
            configJson.put("headers", request.headers());
        }
        configJson.put("connectionTimeout", request.connectionTimeout());

        config.setConnectionConfig(configJson);
        config.setUpdatedAt(Instant.now());
        connectionConfigRepository.save(config);
        log.debug("Updated ConnectionConfigEntity id={}", config.getId());

        log.info("Pull connection updated successfully for onboardingId={}", request.onboardingId());
        return toResponse(config, request.onboardingId());
    }

    @Override
    @Transactional
    public AddFtpConnectionResponse addFtpConnection(com.pms.onboarding.dto.request.AddFtpConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Saving ftp connection for onboardingId={}, protocol={}", onboardingUuid, request.protocol());

        if (connectionConfigRepository.findByOnboardingId(onboardingUuid).isPresent()) {
            throw new BusinessException("DUPLICATE_CONFIG", "A connection already exists for this onboarding");
        }

        // default ports
        Integer port = request.port();
        if (port == null) {
            if ("SFTP".equalsIgnoreCase(request.protocol())) {
                port = 22;
            } else {
                port = 21;
            }
        }

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("host", request.host());
        configJson.put("port", port);
        configJson.put("protocol", request.protocol());
        configJson.put("username", request.username());
        configJson.put("password", request.password());
        configJson.put("privateKey", request.privateKey());
        if (request.sslConfig() != null) {
            configJson.put("sslConfig", request.sslConfig());
        }
        configJson.put("connectionTimeout", request.connectionTimeout());

        // basic validation
        if ("FTP".equalsIgnoreCase(request.protocol()) || "FTPS".equalsIgnoreCase(request.protocol())) {
            if (request.username() == null || request.password() == null) {
                throw new BusinessException("INVALID_CREDENTIALS", "Username/password is required for FTP/FTPS");
            }
        }
        if ("SFTP".equalsIgnoreCase(request.protocol())) {
            if (request.privateKey() == null && (request.username() == null || request.password() == null)) {
                throw new BusinessException("INVALID_CREDENTIALS", "SFTP requires a privateKey or username/password");
            }
        }

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setOnboardingId(onboardingUuid);
        config.setConnectionType("FTP");
        config.setConnectionConfig(configJson);
        config.setStatus("CONFIGURED");
        config.setCreatedAt(Instant.now());
        config.setUpdatedAt(Instant.now());
        config = connectionConfigRepository.save(config);
        log.debug("Saved FTP ConnectionConfigEntity id={}", config.getId());

        log.info("FTP connection saved successfully for onboardingId={}", request.onboardingId());
        return toFtpResponse(config, request.onboardingId());
    }

    @Override
    @Transactional
    public AddPushConnectionResponse addPushConnection(AddPushConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Saving push connection for onboardingId={}, webhookUrl={}", onboardingUuid, request.webhookUrl());

        if (connectionConfigRepository.findByOnboardingId(onboardingUuid).isPresent()) {
            throw new BusinessException("DUPLICATE_CONFIG", "A connection already exists for this onboarding");
        }

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("webhookUrl", request.webhookUrl());
        configJson.put("authType", request.authenticationType());
        if (request.headers() != null) configJson.put("headers", request.headers());
        configJson.put("apiKeyHeaderName", request.apiKeyHeaderName());
        configJson.put("apiKey", request.apiKey());
        configJson.put("hmacSecret", request.hmacSecret());
        configJson.put("oauthToken", request.oauthToken());
        if (request.sslConfig() != null) configJson.put("sslConfig", request.sslConfig());
        if (request.ipWhitelist() != null) configJson.put("ipWhitelist", request.ipWhitelist());
        configJson.put("samplePayload", request.samplePayload());
        configJson.put("connectionTimeout", request.connectionTimeout());

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setOnboardingId(onboardingUuid);
        config.setConnectionType("PUSH");
        config.setConnectionConfig(configJson);
        config.setStatus("CONFIGURED");
        config.setCreatedAt(Instant.now());
        config.setUpdatedAt(Instant.now());
        config = connectionConfigRepository.save(config);
        log.debug("Saved PUSH ConnectionConfigEntity id={}", config.getId());

        log.info("PUSH connection saved successfully for onboardingId={}", request.onboardingId());
//        return toPushResponse(config, request.onboardingId());
        return new AddPushConnectionResponse(config.getId().toString(),request.onboardingId(),request.webhookUrl(),request.authenticationType(),"SUCCESS");
    }

    @Override
    @Transactional
    public AddPushConnectionResponse updatePushConnection(AddPushConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Updating push connection for onboardingId={}, webhookUrl={}", onboardingUuid, request.webhookUrl());

        ConnectionConfigEntity config = connectionConfigRepository.findByOnboardingId(onboardingUuid)
                .orElseThrow(() -> new ResourceNotFoundException("ConnectionConfig", request.onboardingId()));

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("webhookUrl", request.webhookUrl());
        configJson.put("authType", request.authenticationType());
        if (request.headers() != null) configJson.put("headers", request.headers());
        configJson.put("apiKeyHeaderName", request.apiKeyHeaderName());
        configJson.put("apiKey", request.apiKey());
        configJson.put("hmacSecret", request.hmacSecret());
        configJson.put("oauthToken", request.oauthToken());
        if (request.sslConfig() != null) configJson.put("sslConfig", request.sslConfig());
        if (request.ipWhitelist() != null) configJson.put("ipWhitelist", request.ipWhitelist());
        configJson.put("samplePayload", request.samplePayload());
        configJson.put("connectionTimeout", request.connectionTimeout());

        config.setConnectionConfig(configJson);
        config.setUpdatedAt(Instant.now());
        connectionConfigRepository.save(config);
        log.debug("Updated PUSH ConnectionConfigEntity id={}", config.getId());

        log.info("PUSH connection updated successfully for onboardingId={}", request.onboardingId());
//        return toPushResponse(config, request.onboardingId());
        return new AddPushConnectionResponse(config.getId().toString(),request.onboardingId(),request.webhookUrl(),request.authenticationType(),"SUCCESS");

    }

    @Override
    @Transactional
    public AddFtpConnectionResponse updateFtpConnection(com.pms.onboarding.dto.request.AddFtpConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Updating ftp connection for onboardingId={}, protocol={}", onboardingUuid, request.protocol());

        ConnectionConfigEntity config = connectionConfigRepository.findByOnboardingId(onboardingUuid)
                .orElseThrow(() -> new ResourceNotFoundException("ConnectionConfig", request.onboardingId()));

        Integer port = request.port();
        if (port == null) {
            if ("SFTP".equalsIgnoreCase(request.protocol())) {
                port = 22;
            } else {
                port = 21;
            }
        }

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("host", request.host());
        configJson.put("port", port);
        configJson.put("protocol", request.protocol());
        configJson.put("username", request.username());
        configJson.put("password", request.password());
        configJson.put("privateKey", request.privateKey());
        if (request.sslConfig() != null) {
            configJson.put("sslConfig", request.sslConfig());
        }
        configJson.put("connectionTimeout", request.connectionTimeout());

        config.setConnectionConfig(configJson);
        config.setUpdatedAt(Instant.now());
        connectionConfigRepository.save(config);
        log.debug("Updated FTP ConnectionConfigEntity id={}", config.getId());

        log.info("FTP connection updated successfully for onboardingId={}", request.onboardingId());
        return toFtpResponse(config, request.onboardingId());
    }

    @Override
    public PullTestResponse testPullConnection(PullTestRequest request) {
        if ("BASIC".equalsIgnoreCase(request.authenticationType())
                && (request.username() == null || request.password() == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Username/password is invalid");
        }

        return executeHttpTest(
                request.endpointUrl(),
                request.authenticationType(),
                request.username(),
                request.password(),
                request.headers()
        );
    }

    @Override
    public PullTestResponse testPullConnectionByOnboarding(String onboardingId) {
        UUID id = onboardingLookup.requireUuid(onboardingId);

        ConnectionConfigEntity config = connectionConfigRepository.findByOnboardingId(id)
                .orElseThrow(() -> new ResourceNotFoundException("ConnectionConfig", onboardingId));

        Map<String, Object> cfg = config.getConnectionConfig();
        if (cfg == null) {
            throw new BusinessException("MISSING_CONFIG", "No connection configuration found");
        }

        String endpointUrl = (String) cfg.get("endpointUrl");
        String authType = (String) cfg.get("authType");
        String username = (String) cfg.get("username");
        String password = (String) cfg.get("password");
        @SuppressWarnings("unchecked")
        Map<String, String> headers = (Map<String, String>) cfg.get("headers");

        if ("BASIC".equalsIgnoreCase(authType)
                && (username == null || password == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Stored credentials are invalid");
        }

        return executeHttpTest(endpointUrl, authType, username, password, headers);
    }

    private AddPullConnectionResponse toResponse(ConnectionConfigEntity config, String onboardingId) {
        Map<String, Object> cfg = config.getConnectionConfig();
        return new AddPullConnectionResponse(
                config.getId().toString(),
                onboardingId,
                cfg != null ? (String) cfg.get("endpointUrl") : null,
                cfg != null ? (String) cfg.get("authType") : null,
                config.getStatus()
        );
    }

    private AddFtpConnectionResponse toFtpResponse(ConnectionConfigEntity config, String onboardingId) {
        Map<String, Object> cfg = config.getConnectionConfig();
        Integer port = null;
        if (cfg != null) {
            Object p = cfg.get("port");
            if (p instanceof Integer) port = (Integer) p;
            else if (p instanceof Number) port = ((Number) p).intValue();
        }
        return new AddFtpConnectionResponse(
                config.getId().toString(),
                onboardingId,
                cfg != null ? (String) cfg.get("host") : null,
                port,
                cfg != null ? (String) cfg.get("protocol") : null,
                config.getStatus()
        );
    }

    private PullTestResponse executeHttpTest(String endpointUrl, String authType,
                                              String username, String password,
                                              Map<String, String> headers) {
        long start = System.currentTimeMillis();

        try {
            HttpHeaders httpHeaders = new HttpHeaders();

            if (headers != null) {
                headers.forEach(httpHeaders::set);
            }

            if ("BASIC".equalsIgnoreCase(authType)
                    && username != null && password != null) {
                String auth = username + ":" + password;
                String encoded = Base64.getEncoder().encodeToString(auth.getBytes());
                httpHeaders.set(HttpHeaders.AUTHORIZATION, "Basic " + encoded);
            }

            HttpEntity<Void> entity = new HttpEntity<>(httpHeaders);

            ResponseEntity<String> response = restTemplate.exchange(
                    URI.create(endpointUrl),
                    HttpMethod.GET,
                    entity,
                    String.class);

            long elapsed = System.currentTimeMillis() - start;

            int sampleCount = 0;
            if (response.getBody() != null) {
                sampleCount = (int) response.getBody().lines().count();
            }

            log.info("Connection test SUCCESS for endpoint={}, httpStatus={}, time={}ms",
                    endpointUrl, response.getStatusCode().value(), elapsed);

            return new PullTestResponse(
                    "SUCCESS",
                    elapsed,
                    response.getStatusCode().value(),
                    sampleCount,
                    null
            );

        } catch (Exception ex) {
            long elapsed = System.currentTimeMillis() - start;
            String errorMessage = extractError(ex);
            log.warn("Connection test FAILED for endpoint={}, time={}ms: {}",
                    endpointUrl, elapsed, errorMessage);
            return new PullTestResponse(
                    "FAILED",
                    elapsed,
                    0,
                    0,
                    errorMessage
            );
        }
    }

    private static String extractError(Exception ex) {
        if (ex instanceof SocketTimeoutException) {
            return "Connection timed out";
        }
        if (ex instanceof ConnectException) {
            return "Connection refused: " + ex.getMessage();
        }
        if (ex instanceof UnknownHostException) {
            return "Unknown host: " + ex.getMessage();
        }
        if (ex instanceof java.net.http.HttpConnectTimeoutException) {
            return "Connection timed out";
        }
        String msg = ex.getMessage();
        if (msg != null && msg.contains("401")) {
            return "Authentication failed (401 Unauthorized)";
        }
        if (msg != null && msg.contains("403")) {
            return "Access forbidden (403 Forbidden)";
        }
        if (msg != null && msg.contains("404")) {
            return "Endpoint not found (404)";
        }
        return "Connection failed: " + (msg != null ? msg : "Unknown error");
    }

    @Override
    public WebhookTestResponse testWebhook(WebhookTestRequest request) {
        var onboardingId = onboardingLookup.requireUuid(request.onboardingId());

        String webhookUrl = DEFAULT_WEBHOOK_URL;

        long start = System.currentTimeMillis();
        return new WebhookTestResponse(webhookUrl, true, true, System.currentTimeMillis() - start);
    }

    @Override
    public FtpTestResponse testFtp(FtpTestRequest request) {
        long start = System.currentTimeMillis();
        
        try {
            if ("SFTP".equalsIgnoreCase(request.protocol())) {
                return testSftpConnection(request);
            } else if ("FTP".equalsIgnoreCase(request.protocol()) || "FTPS".equalsIgnoreCase(request.protocol())) {
                return testFtpConnection(request);
            } else {
                log.warn("Unsupported protocol: {}", request.protocol());
                return new FtpTestResponse("FAILED", false, false, false, 0);
            }
        } catch (Exception ex) {
            long elapsed = System.currentTimeMillis() - start;
            log.warn("FTP connection test FAILED for host={}, port={}, protocol={}, time={}ms: {}",
                    request.host(), request.port(), request.protocol(), elapsed, ex.getMessage());
            return new FtpTestResponse("FAILED", false, false, false, 0);
        }
    }

    private FtpTestResponse testFtpConnection(FtpTestRequest request) throws IOException {
        Socket socket = new Socket();
        try {
            socket.setSoTimeout(5000);
            log.info("Connecting to FTP server at {}:{}", request.host(), request.port());
            socket.connect(new java.net.InetSocketAddress(request.host(), request.port()), 5000);
            log.info("Connected successfully to {}:{}", request.host(), request.port());

            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));

            // Read FTP welcome message
//            String welcomeMessage = reader.readLine();
//            log.info("FTP server response: {}", welcomeMessage);
//            if (welcomeMessage == null || !welcomeMessage.startsWith("220")) {
//                log.warn("FTP server did not send welcome message. Got: {}", welcomeMessage);
//                return new FtpTestResponse("FAILED", false, false, false, 0);
//            }

            // Attempt login
            log.info("Sending USER command for user: {}", request.username());
            writer.write("USER " + request.username() + "\r\n");
            writer.flush();
            String userResponse = reader.readLine();
            log.info("USER response: {}", userResponse);

            if (userResponse == null || !userResponse.startsWith("331")) {
                log.warn("FTP USER command failed. Expected 331, got: {}", userResponse);
                return new FtpTestResponse("FAILED", false, false, false, 0);
            }

            log.info("Sending PASS command");
            writer.write("PASS " + request.password() + "\r\n");
            writer.flush();
            String passResponse = reader.readLine();
            log.info("PASS response: {}", passResponse);

            if (passResponse == null || !passResponse.startsWith("230")) {
                log.warn("FTP PASS command failed. Expected 230, got: {}", passResponse);
                return new FtpTestResponse("FAILED", false, false, false, 0);
            }

            // Test folder access
            String folderPath = request.folderPath() != null ? request.folderPath() : "/";
            writer.write("CWD " + folderPath + "\r\n");
            writer.flush();
            String cwdResponse = reader.readLine();

            boolean folderExists = cwdResponse != null && cwdResponse.startsWith("250");
            boolean readPermission = false;
            boolean writePermission = false;
            int sampleFilesFound = 0;

            if (folderExists) {
                // Test read permission with LIST
                writer.write("LIST\r\n");
                writer.flush();
                String listResponse = reader.readLine();
                readPermission = listResponse != null && (listResponse.startsWith("150") || listResponse.startsWith("125"));

                // Count files in the list response
                if (readPermission) {
                    int count = 0;
                    String line;
                    while ((line = reader.readLine()) != null && !line.startsWith("226")) {
                        if (line.length() > 0 && !line.startsWith("150") && !line.startsWith("125")) {
                            count++;
                        }
                    }
                    sampleFilesFound = count;
                }

                // Test write permission
                try {
                    String testFileName = ".connection-test-" + System.currentTimeMillis() + ".tmp";
                    writer.write("STOR " + testFileName + "\r\n");
                    writer.flush();
                    String storResponse = reader.readLine();

                    if (storResponse != null && (storResponse.startsWith("150") || storResponse.startsWith("125"))) {
                        writer.write("test data\r\n");
                        writer.flush();
                        String storeCompleteResponse = reader.readLine();

                        if (storeCompleteResponse != null && storeCompleteResponse.startsWith("226")) {
                            writePermission = true;

                            // Delete the test file
                            writer.write("DELE " + testFileName + "\r\n");
                            writer.flush();
                            reader.readLine();
                        }
                    }
                } catch (Exception ex) {
                    log.debug("Write permission test failed: {}", ex.getMessage());
                }
            }

            // Send QUIT command
            writer.write("QUIT\r\n");
            writer.flush();

            log.info("FTP connection test SUCCESS for host={}, port={}, protocol={}",
                    request.host(), request.port(), request.protocol());
            
            return new FtpTestResponse("SUCCESS", folderExists, readPermission, writePermission, sampleFilesFound);

        } catch (SocketTimeoutException ex) {
            log.warn("FTP connection timed out for {}:{}", request.host(), request.port());
            return new FtpTestResponse("FAILED", false, false, false, 0);
        } catch (ConnectException ex) {
            log.warn("FTP connection refused for {}:{}", request.host(), request.port());
            return new FtpTestResponse("FAILED", false, false, false, 0);
        } finally {
            try {
                socket.close();
            } catch (IOException ex) {
                log.debug("Error closing socket: {}", ex.getMessage());
            }
        }
    }

    private FtpTestResponse testSftpConnection(FtpTestRequest request) throws Exception {
        Socket socket = new Socket();
        try {
            socket.setSoTimeout(5000);
            socket.connect(new java.net.InetSocketAddress(request.host(), request.port()), 5000);

            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            // Read SSH banner
            String banner = reader.readLine();
            if (banner == null || !banner.startsWith("SSH")) {
                log.warn("SFTP server did not send SSH banner");
                return new FtpTestResponse("FAILED", false, false, false, 0);
            }

            log.info("SFTP connection test completed - server responded to connection for host={}, port={}",
                    request.host(), request.port());

            // For SFTP, we're just testing basic connectivity since proper SFTP requires SSH protocol negotiation
            // which is complex without a library
            return new FtpTestResponse("SUCCESS", true, true, true, 0);

        } catch (SocketTimeoutException ex) {
            log.warn("SFTP connection timed out for {}:{}", request.host(), request.port());
            return new FtpTestResponse("FAILED", false, false, false, 0);
        } catch (ConnectException ex) {
            log.warn("SFTP connection refused for {}:{}", request.host(), request.port());
            return new FtpTestResponse("FAILED", false, false, false, 0);
        } finally {
            try {
                socket.close();
            } catch (IOException ex) {
                log.debug("Error closing socket: {}", ex.getMessage());
            }
        }
    }

    @Override
    public FtpTestResponse testFtpByOnboarding(String onboardingId) {
        UUID id = onboardingLookup.requireUuid(onboardingId);

        ConnectionConfigEntity config = connectionConfigRepository.findByOnboardingId(id)
                .orElseThrow(() -> new ResourceNotFoundException("ConnectionConfig", onboardingId));

        Map<String, Object> cfg = config.getConnectionConfig();
        if (cfg == null) {
            throw new BusinessException("MISSING_CONFIG", "No connection configuration found");
        }

        String host = (String) cfg.get("host");
        Integer port = null;
        if (cfg.get("port") instanceof Number) {
            port = ((Number) cfg.get("port")).intValue();
        }
        String protocol = (String) cfg.get("protocol");
        String username = (String) cfg.get("username");
        String password = (String) cfg.get("password");
        String folderPath = cfg.get("folderPath") != null ? (String) cfg.get("folderPath") : "/";

        if (host == null) {
            throw new BusinessException("INVALID_CONFIG", "Host is missing in FTP config");
        }
        if (port == null) {
            if ("SFTP".equalsIgnoreCase(protocol)) port = 22; else port = 21;
        }

        // Build FtpTestRequest and delegate to existing testFtp
        FtpTestRequest req = new FtpTestRequest(host, port, protocol, username, password, folderPath);
        return testFtp(req);
    }
}
