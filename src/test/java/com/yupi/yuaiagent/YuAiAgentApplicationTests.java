package com.yupi.yuaiagent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;

@EnabledIfSystemProperty(named = "runAiIntegrationTests", matches = "true")
@SpringBootTest
class YuAiAgentApplicationTests {

    @Test
    void contextLoads() {
    }
}
