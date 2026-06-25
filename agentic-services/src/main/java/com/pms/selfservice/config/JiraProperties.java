package com.pms.selfservice.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "jira")
public class JiraProperties {
    private String baseUrl = "";
    private String username = "";
    private String apiToken = "";
    private String projectKey = "INT";
    private String issueType = "Task";
    private boolean enabled = false;
}

