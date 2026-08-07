package com.yupi.yuaiagent.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfSystemProperty(named = "runAiIntegrationTests", matches = "true")
@SpringBootTest(properties = "app.rag.redis.initialize-documents=false")
class RedisVectorSearchServiceTest {
    @Autowired
    private RedisVectorSearchService redisVectorSearchService;

    @Test
    void shouldSearchExistingKnowledgeBase() {
        List<Document> results =
                redisVectorSearchService.search("恋爱中发生争吵后应该怎么沟通？");

        assertThat(results).isNotEmpty();

        results.forEach(document -> {
            System.out.printf(
                    "score=%s, id=%s, text=%s%n",
                    document.getScore(),
                    document.getId(),
                    document.getText()
            );
        });
    }
}
