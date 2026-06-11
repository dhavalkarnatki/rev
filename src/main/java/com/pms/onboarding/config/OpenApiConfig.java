package com.pms.onboarding.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

@Configuration
public class OpenApiConfig {

    private static final Logger log = LoggerFactory.getLogger(OpenApiConfig.class);

    @Bean
    public OpenAPI openAPI() {
        log.info("Initializing OpenAPI documentation");
        return new OpenAPI()
                .info(new Info()
                        .title("PMS Onboarding Service API")
                        .description("Onboarding microservice for PMS integrations")
                        .version("1.0.0")
                        .contact(new Contact().name("PMS Team"))
                        .license(new License().name("Proprietary")));
    }

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        log.info("Initializing RestTemplate bean");
        return builder.build();
    }
}
