package com.pms.selfservice.integration.ai.tools;

import com.pms.selfservice.domain.enums.AuthMethod;
import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.model.AgentContext;
import com.pms.selfservice.domain.model.ConnectivityConfig;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Evaluates the completeness and correctness of the connectivity configuration
 * before triggering an actual connection test. Returns a readiness score (0–100).
 */
@Component
public class ConnectivityReadinessTool implements AgentTool {

    @Override
    public String getName() {
        return "ConnectivityReadinessTool";
    }

    @Override
    public Object execute(AgentContext context) {
        Map<String, Object> result = new LinkedHashMap<>();
        List<String> issues  = new ArrayList<>();
        List<String> passing = new ArrayList<>();

        // ConnectivityConfig is not directly in AgentContext — check toolResults from prior run
        // or use context fields
        ConnectivityMethod method = context.getConnectivityMethod();
        if (method == null) {
            result.put("score", 0);
            result.put("issues", List.of("connectivityMethod is not set"));
            return result;
        }
        passing.add("connectivityMethod=" + method);

        switch (method) {
            case API_PULL, API_PUSH -> checkApi(context, issues, passing);
            case SFTP               -> checkSftp(context, issues, passing);
        }

        int score = issues.isEmpty() ? 100 : Math.max(0, 100 - (issues.size() * 20));
        result.put("score", score);
        result.put("passing", passing);
        result.put("issues", issues);
        result.put("ready", issues.isEmpty());
        return result;
    }

    private void checkApi(AgentContext ctx, List<String> issues, List<String> passing) {
        // Pull from toolResults if ConnectivityConfig was stored by submission service
        Object cfgObj = ctx.getToolResults().get("connectivityConfig");
        if (cfgObj instanceof ConnectivityConfig cfg) {
            if (!StringUtils.hasText(cfg.getEndpointUrl())) {
                issues.add("endpointUrl is missing");
            } else {
                passing.add("endpointUrl present");
            }
            checkAuth(cfg.getAuthMethod(), cfg, issues, passing);
        } else {
            issues.add("Connectivity config not available for readiness check");
        }
    }

    private void checkSftp(AgentContext ctx, List<String> issues, List<String> passing) {
        Object cfgObj = ctx.getToolResults().get("connectivityConfig");
        if (cfgObj instanceof ConnectivityConfig cfg) {
            if (!StringUtils.hasText(cfg.getHost()))            issues.add("host is missing");
            else passing.add("host present");
            if (!StringUtils.hasText(cfg.getUsername()))        issues.add("username is missing");
            else passing.add("username present");
            if (!StringUtils.hasText(cfg.getRemoteDirectory())) issues.add("remoteDirectory is missing");
            else passing.add("remoteDirectory present");
        } else {
            issues.add("Connectivity config not available for readiness check");
        }
    }

    private void checkAuth(AuthMethod auth, ConnectivityConfig cfg,
                            List<String> issues, List<String> passing) {
        if (auth == null) { issues.add("authMethod is not set"); return; }
        switch (auth) {
            case API_KEY -> {
                if (!StringUtils.hasText(cfg.getApiKey())) issues.add("apiKey missing for API_KEY auth");
                else passing.add("API_KEY credentials present");
            }
            case BASIC -> {
                if (!StringUtils.hasText(cfg.getUsername())) issues.add("username missing for BASIC auth");
                if (!StringUtils.hasText(cfg.getPassword())) issues.add("password missing for BASIC auth");
                if (StringUtils.hasText(cfg.getUsername()) && StringUtils.hasText(cfg.getPassword()))
                    passing.add("BASIC credentials present");
            }
            case BEARER -> {
                if (!StringUtils.hasText(cfg.getBearerToken())) issues.add("bearerToken missing for BEARER auth");
                else passing.add("BEARER token present");
            }
            case OAUTH2_CLIENT_CREDENTIALS -> {
                boolean ok = StringUtils.hasText(cfg.getOauthTokenUrl())
                    && StringUtils.hasText(cfg.getOauthClientId())
                    && StringUtils.hasText(cfg.getOauthClientSecret());
                if (!ok) issues.add("OAuth2 credentials incomplete (tokenUrl, clientId, clientSecret required)");
                else passing.add("OAuth2 credentials present");
            }
            default -> passing.add("auth=" + auth);
        }
    }
}

