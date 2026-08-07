package com.yupi.yuaiagent.rag;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.rag.DashScopeDocumentRetriever;
import com.alibaba.cloud.ai.dashscope.rag.DashScopeDocumentRetrieverOptions;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.Assert;

@Configuration
public class LoveAppRagCloudAdvisorConfig {

    private final String dashScopeApiKey;
    private final String knowledgeIndex;

    public LoveAppRagCloudAdvisorConfig(
            @Value("${spring.ai.dashscope.api-key}") String dashScopeApiKey,
            @Value("${app.rag.cloud.index-name}") String knowledgeIndex) {
        Assert.hasText(dashScopeApiKey, "spring.ai.dashscope.api-key must not be blank");
        Assert.hasText(knowledgeIndex, "app.rag.cloud.index-name must not be blank");
        this.dashScopeApiKey = dashScopeApiKey;
        this.knowledgeIndex = knowledgeIndex;
    }

    @Bean
    public Advisor loveAppRagCloudAdvisor() {
        DashScopeApi dashScopeApi = DashScopeApi.builder()
                .apiKey(dashScopeApiKey)
                .build();
        DocumentRetriever documentRetriever = new DashScopeDocumentRetriever(
                dashScopeApi,
                DashScopeDocumentRetrieverOptions.builder()
                        .indexName(knowledgeIndex)
                        .build()
        );
        return RetrievalAugmentationAdvisor.builder()
                .documentRetriever(documentRetriever)
                .build();
    }
}
