package com.pms.selfservice.config;

import com.pms.selfservice.integration.ai.AiAgentClient;
import com.pms.selfservice.integration.ai.GeminiAiAgentClient;
import com.pms.selfservice.integration.ai.StubAiAgentClient;
import com.pms.selfservice.integration.ai.PromptBuilder;
import com.pms.selfservice.integration.ai.PromptService;
import com.pms.selfservice.integration.ai.adaptation.XsltAdaptationPromptBuilder;
import com.pms.selfservice.integration.ai.adaptation.XsltAdaptationService;
import com.pms.selfservice.integration.ai.domain.DomainDetector;
import com.pms.selfservice.integration.ai.json.JsonSchemaAnalyzer;
import com.pms.selfservice.integration.ai.mapping.MappingEngine;
import com.pms.selfservice.integration.ai.xslt.GenericXsltLoader;
import com.pms.selfservice.integration.ai.xslt.JsonStructureAnalyzer;
import com.pms.selfservice.integration.ai.xslt.FieldPathValidator;
import com.pms.selfservice.integration.ai.xslt.SimilarityMatcher;
import com.pms.selfservice.integration.ai.xslt.PlaceholderFiller;
import com.pms.selfservice.integration.jira.JiraPublisher;
import com.pms.selfservice.integration.jira.JiraRestPublisher;
import com.pms.selfservice.integration.jira.StubJiraPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

@Slf4j
@Configuration
public class AppConfig {

    @Bean
    public JiraPublisher jiraPublisher(JiraProperties jiraProperties,
                                       RestClient.Builder restClientBuilder,
                                       ObjectMapper objectMapper) {
        if (jiraProperties.isEnabled() && StringUtils.hasText(jiraProperties.getBaseUrl())) {
            log.info("Jira integration ENABLED — using JiraRestPublisher, project={}", jiraProperties.getProjectKey());
            return new JiraRestPublisher(jiraProperties, restClientBuilder, objectMapper);
        }
        log.warn("Jira integration DISABLED — using StubJiraPublisher (set jira.enabled=true to activate)");
        return new StubJiraPublisher();
    }

    @Bean
    public AiAgentClient aiAgentClient(GeminiProperties geminiProperties,
                                       RestClient.Builder restClientBuilder,
                                       ObjectMapper objectMapper,
                                       PromptBuilder promptBuilder) {
        if (StringUtils.hasText(geminiProperties.getApiKey())) {
            log.info("Gemini AI integration ENABLED — model={} apiVersion={} baseUrl={}",
                geminiProperties.getModel(), geminiProperties.getApiVersion(), geminiProperties.getBaseUrl());
            return new GeminiAiAgentClient(geminiProperties, restClientBuilder, objectMapper, promptBuilder);
        }
        log.warn("Gemini AI integration DISABLED — using StubAiAgentClient (set GOOGLE_AI_API_KEY to activate)");
        return new StubAiAgentClient();
    }

    @Bean
    public DomainDetector domainDetector(ObjectMapper objectMapper) {
        return new DomainDetector(objectMapper);
    }

    @Bean
    public JsonSchemaAnalyzer jsonSchemaAnalyzer(ObjectMapper objectMapper) {
        return new JsonSchemaAnalyzer(objectMapper);
    }

    @Bean
    public GenericXsltLoader genericXsltLoader(ObjectMapper objectMapper) {
        return new GenericXsltLoader(objectMapper);
    }

    @Bean
    public PlaceholderFiller placeholderFiller() {
        return new PlaceholderFiller();
    }

    @Bean
    public JsonStructureAnalyzer jsonStructureAnalyzer(ObjectMapper objectMapper) {
        return new JsonStructureAnalyzer(objectMapper);
    }

    @Bean
    public FieldPathValidator fieldPathValidator() {
        return new FieldPathValidator();
    }

    @Bean
    public SimilarityMatcher similarityMatcher() {
        return new SimilarityMatcher();
    }

    @Bean
    public MappingEngine mappingEngine(JsonSchemaAnalyzer jsonSchemaAnalyzer) {
        return new MappingEngine(jsonSchemaAnalyzer);
    }

    @Bean
    public XsltAdaptationPromptBuilder xsltAdaptationPromptBuilder(
        PromptService promptService,
        GenericXsltLoader genericXsltLoader,
        JsonSchemaAnalyzer jsonSchemaAnalyzer,
        MappingEngine mappingEngine
    ) {
        return new XsltAdaptationPromptBuilder(
            promptService,
            genericXsltLoader,
            jsonSchemaAnalyzer,
            mappingEngine
        );
    }

    @Bean
    public XsltAdaptationService xsltAdaptationService(
        DomainDetector domainDetector,
        GenericXsltLoader genericXsltLoader,
        JsonSchemaAnalyzer jsonSchemaAnalyzer,
        MappingEngine mappingEngine,
        XsltAdaptationPromptBuilder promptBuilder,
        PlaceholderFiller placeholderFiller,
        AiAgentClient aiAgentClient,
        JsonStructureAnalyzer jsonStructureAnalyzer,
        FieldPathValidator fieldPathValidator,
        SimilarityMatcher similarityMatcher
    ) {
        return new XsltAdaptationService(
            domainDetector,
            genericXsltLoader,
            jsonSchemaAnalyzer,
            mappingEngine,
            promptBuilder,
            placeholderFiller,
            aiAgentClient,
            jsonStructureAnalyzer,
            fieldPathValidator,
            similarityMatcher
        );
    }
}

