package com.yupi.yuaiagent.rag;

import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


//构建过滤条件和Advisor
@Configuration
public class LoveAppRagAdvisorConfig {
    @Bean
    public Advisor loveAppLocalRagAdvisor(RedisVectorStore redisVectorStore){
        //增加过滤器
        // FilterExpressionBuilder b=new FilterExpressionBuilder();
        // Expression filter = b.and(
        //         b.eq("source_type", "local"),
        //         b.eq("document_kind", "love_guide")
        // ).build();
        //构建文档检索器
        DocumentRetriever documentRetriever = VectorStoreDocumentRetriever
                .builder()
                .vectorStore(redisVectorStore)
                .similarityThreshold(0.5)
                .topK(6)
                .build();

        return RetrievalAugmentationAdvisor.builder()
                .documentRetriever(documentRetriever)
                .build();
    }

}
