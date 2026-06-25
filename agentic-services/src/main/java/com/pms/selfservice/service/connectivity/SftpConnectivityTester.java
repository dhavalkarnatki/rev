package com.pms.selfservice.service.connectivity;

import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import com.pms.selfservice.domain.dto.ConnectionTestResponse;
import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.model.ConnectionTestRequest;
import com.pms.selfservice.util.MaskingUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Tests SFTP connectivity using JSch.
 * Validates host/port/auth and optionally lists the remote directory.
 * Never logs or returns credentials.
 */
@Slf4j
@Component
public class SftpConnectivityTester implements ConnectivityTester {

    private static final int DEFAULT_PORT    = 22;
    private static final int CONNECT_TIMEOUT = 10_000;

    @Override
    public ConnectivityMethod getSupportedMethod() {
        return ConnectivityMethod.SFTP;
    }

    @Override
    public ConnectionTestResponse test(ConnectionTestRequest request) {
        List<String> diagnostics = new ArrayList<>();
        long start = System.currentTimeMillis();

        // ── Validate inputs ────────────────────────────────────────────────
        if (!StringUtils.hasText(request.getHost())) {
            return ConnectionTestResponse.failure(getSupportedMethod(),
                "SFTP host is required", "SFTP_MISSING_HOST", 0, diagnostics);
        }
        if (!StringUtils.hasText(request.getUsername())) {
            return ConnectionTestResponse.failure(getSupportedMethod(),
                "SFTP username is required", "SFTP_MISSING_USER", 0, diagnostics);
        }
        int port = request.getPort() != null ? request.getPort() : DEFAULT_PORT;
        if (port < 1 || port > 65535) {
            return ConnectionTestResponse.failure(getSupportedMethod(),
                "Invalid port: " + port, "SFTP_INVALID_PORT", 0, diagnostics);
        }

        diagnostics.add("Host: " + request.getHost() + ":" + port);
        diagnostics.add("User: " + request.getUsername());

        Session session = null;
        ChannelSftp channel = null;
        JSch jsch = new JSch();

        try {
            // ── Configure auth ─────────────────────────────────────────────
            if (request.getAuthMethod() != null) {
                switch (request.getAuthMethod()) {
                    case SSH_KEY -> {
                        if (StringUtils.hasText(request.getSshPrivateKey())) {
                            byte[] keyBytes = request.getSshPrivateKey().getBytes(StandardCharsets.UTF_8);
                            jsch.addIdentity("pms-key", keyBytes, null, null);
                            diagnostics.add("Auth: SSH_KEY (key length=" + keyBytes.length + ")");
                        } else {
                            return ConnectionTestResponse.failure(getSupportedMethod(),
                                "SSH private key is required for SSH_KEY auth", "SFTP_MISSING_KEY", 0, diagnostics);
                        }
                    }
                    case PASSWORD -> diagnostics.add("Auth: PASSWORD");
                    default       -> diagnostics.add("Auth: " + request.getAuthMethod());
                }
            }

            // ── Connect session ────────────────────────────────────────────
            session = jsch.getSession(request.getUsername(), request.getHost(), port);
            session.setConfig("StrictHostKeyChecking", "no");
            session.setConfig("PreferredAuthentications", "publickey,password");
            session.setTimeout(CONNECT_TIMEOUT);

            if (StringUtils.hasText(request.getPassword())) {
                session.setPassword(request.getPassword());
            }

            session.connect(CONNECT_TIMEOUT);
            diagnostics.add("Session: connected");

            // ── Open SFTP channel ──────────────────────────────────────────
            channel = (ChannelSftp) session.openChannel("sftp");
            channel.connect(CONNECT_TIMEOUT);
            diagnostics.add("SFTP channel: open");

            // ── Optional directory check ───────────────────────────────────
            if (StringUtils.hasText(request.getRemoteDirectory())) {
                try {
                    channel.ls(request.getRemoteDirectory());
                    diagnostics.add("Remote directory '" + request.getRemoteDirectory() + "': accessible");
                } catch (Exception e) {
                    diagnostics.add("Remote directory '" + request.getRemoteDirectory()
                        + "': not accessible — " + e.getMessage());
                }
            }

            long latency = System.currentTimeMillis() - start;
            log.info("SFTP test succeeded host={}:{} user={} latencyMs={}",
                request.getHost(), port, request.getUsername(), latency);
            return ConnectionTestResponse.success(getSupportedMethod(),
                "SFTP connection successful", latency, diagnostics);

        } catch (JSchException e) {
            diagnostics.add("JSchException: " + MaskingUtils.sanitizeMessage(e.getMessage()));
            log.warn("SFTP test failed host={}:{} error={}", request.getHost(), port,
                MaskingUtils.sanitizeMessage(e.getMessage()));
            String code = e.getMessage() != null && e.getMessage().contains("Auth") ? "SFTP_AUTH_FAIL" : "SFTP_CONN_FAIL";
            return ConnectionTestResponse.failure(getSupportedMethod(),
                "SFTP connection failed: " + MaskingUtils.sanitizeMessage(e.getMessage()),
                code, 0, diagnostics);

        } finally {
            if (channel != null && channel.isConnected()) channel.disconnect();
            if (session != null && session.isConnected()) session.disconnect();
        }
    }
}

