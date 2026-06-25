package com.pms.onboarding.service.impl;

import com.pms.onboarding.dto.request.AddFtpConnectionRequest;
import com.pms.onboarding.dto.request.FtpTestRequest;
import com.pms.onboarding.dto.response.AddFtpConnectionResponse;
import com.pms.onboarding.dto.response.FtpTestResponse;
import com.pms.onboarding.exception.BusinessException;
import com.pms.onboarding.exception.ResourceNotFoundException;
import com.pms.onboarding.model.ConnectionConfigEntity;
import com.pms.onboarding.repository.ConnectionConfigJpaRepository;
import com.pms.onboarding.service.FtpConnectionService;
import com.pms.onboarding.service.OnboardingLookupService;
import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.SftpException;
import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ConnectException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Vector;

@Service
@AllArgsConstructor
public class FtpConnectionServiceImpl implements FtpConnectionService {

    private static final Logger log = LoggerFactory.getLogger(FtpConnectionServiceImpl.class);

    private final OnboardingLookupService onboardingLookup;
    private final ConnectionConfigJpaRepository connectionConfigRepository;

    @Override
    @Transactional
    public AddFtpConnectionResponse addFtpConnection(AddFtpConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Saving ftp connection for onboardingId={}, protocol={}", onboardingUuid, request.protocol());

        if (connectionConfigRepository.findByOnboardingId(onboardingUuid).isPresent()) {
            throw new BusinessException("DUPLICATE_CONFIG", "A connection already exists for this onboarding");
        }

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
    public AddFtpConnectionResponse updateFtpConnection(AddFtpConnectionRequest request) {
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

        String privateKey = (String) cfg.get("privateKey");
        FtpTestRequest req = new FtpTestRequest(host, port, protocol, username, password, privateKey, folderPath);
        return testFtp(req);
    }

    private FtpTestResponse testFtpConnection(FtpTestRequest request) throws java.io.IOException {
        Socket socket = new Socket();
        try {
            socket.setSoTimeout(5000);
            log.info("Connecting to FTP server at {}:{}", request.host(), request.port());
            socket.connect(new java.net.InetSocketAddress(request.host(), request.port()), 5000);
            log.info("Connected successfully to {}:{}", request.host(), request.port());

            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));

            String welcomeLine = reader.readLine();
            log.info("FTP server welcome: {}", welcomeLine);
            if (welcomeLine == null || !welcomeLine.startsWith("220")) {
                log.warn("FTP server did not send welcome message. Got: {}", welcomeLine);
                return new FtpTestResponse("FAILED", false, false, false, 0);
            }
            while (reader.ready()) {
                reader.readLine();
            }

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

            String folderPath = request.folderPath() != null ? request.folderPath() : "/";
            writer.write("CWD " + folderPath + "\r\n");
            writer.flush();
            String cwdResponse = reader.readLine();

            boolean folderExists = cwdResponse != null && cwdResponse.startsWith("250");
            boolean readPermission = false;
            boolean writePermission = false;
            int sampleFilesFound = 0;

            if (folderExists) {
                writer.write("LIST\r\n");
                writer.flush();
                String listResponse = reader.readLine();
                readPermission = listResponse != null && (listResponse.startsWith("150") || listResponse.startsWith("125"));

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

                            writer.write("DELE " + testFileName + "\r\n");
                            writer.flush();
                            reader.readLine();
                        }
                    }
                } catch (Exception ex) {
                    log.debug("Write permission test failed: {}", ex.getMessage());
                }
            }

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
            } catch (java.io.IOException ex) {
                log.debug("Error closing socket: {}", ex.getMessage());
            }
        }
    }

    private FtpTestResponse testSftpConnection(FtpTestRequest request) throws Exception {
        JSch jsch = new JSch();
        Session session = null;
        ChannelSftp channelSftp = null;
        try {
            session = jsch.getSession(request.username(), request.host(), request.port());
            session.setConfig("StrictHostKeyChecking", "no");

            if (request.privateKey() != null && !request.privateKey().isBlank()) {
                jsch.addIdentity("sftp-key", request.privateKey().getBytes(), null, null);
            } else if (request.password() != null) {
                session.setPassword(request.password());
            } else {
                log.warn("SFTP requires privateKey or password");
                return new FtpTestResponse("FAILED", false, false, false, 0);
            }

            session.setTimeout(5000);
            session.connect(5000);

            channelSftp = (ChannelSftp) session.openChannel("sftp");
            channelSftp.connect(5000);

            String folderPath = request.folderPath() != null ? request.folderPath() : "/";
            boolean folderExists = false;
            boolean readPermission = false;
            boolean writePermission = false;
            int sampleFilesFound = 0;

            try {
                channelSftp.cd(folderPath);
                folderExists = true;
            } catch (SftpException e) {
                folderExists = false;
            }

            if (folderExists) {
                try {
                    Vector<ChannelSftp.LsEntry> entries = channelSftp.ls(folderPath);
                    readPermission = true;
                    sampleFilesFound = entries.size();
                } catch (SftpException e) {
                    readPermission = false;
                }

                try {
                    channelSftp.mkdir(".pms-temp-test");
                    channelSftp.rmdir(".pms-temp-test");
                    writePermission = true;
                } catch (SftpException e) {
                    writePermission = false;
                }
            }

            log.info("SFTP connection test SUCCESS for host={}, port={}, protocol=SFTP",
                    request.host(), request.port());
            return new FtpTestResponse("SUCCESS", folderExists, readPermission, writePermission, sampleFilesFound);

        } catch (JSchException ex) {
            log.warn("SFTP connection test FAILED for {}:{} - {}", request.host(), request.port(), ex.getMessage());
            return new FtpTestResponse("FAILED", false, false, false, 0);
        } finally {
            if (channelSftp != null && channelSftp.isConnected()) {
                channelSftp.disconnect();
            }
            if (session != null && session.isConnected()) {
                session.disconnect();
            }
        }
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
}
