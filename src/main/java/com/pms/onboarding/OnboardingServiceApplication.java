package com.pms.onboarding;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class OnboardingServiceApplication {

    private static final Logger log = LoggerFactory.getLogger(OnboardingServiceApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(OnboardingServiceApplication.class, args);
    }

    @Bean
    ApplicationRunner showUrls(@Value("${server.port:8081}") int port) {
        return args -> {
            log.info("API Docs     : http://localhost:{}/v3/api-docs", port);
            log.info("Swagger UI   : http://localhost:{}/swagger-ui/index.html", port);
        };
    }
}
