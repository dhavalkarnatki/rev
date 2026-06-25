package com.pms.selfservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
    "google.ai.api-key=",
    "jira.enabled=false"
})
class SelfServiceApplicationTests {

    @Test
    void contextLoads() {
        // Verifies that the application context starts cleanly with all beans wired
    }
}

