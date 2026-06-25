package com.pms.selfservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan("com.pms.selfservice.config")
public class SelfServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(SelfServiceApplication.class, args);
    }
}

