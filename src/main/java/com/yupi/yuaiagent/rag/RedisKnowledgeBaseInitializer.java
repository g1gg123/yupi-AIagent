package com.yupi.yuaiagent.rag;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import cn.hutool.core.lang.UUID;


/**
 * 初始化知识库文档
 * RedisKnowledgeBaseInitializer
 */
@Configuration
public class RedisKnowledgeBaseInitializer {
    //限制每批最多10条
    private static final int EMBEDDING_BATCH_SIZE = 10;
    @Bean
    @ConditionalOnProperty(
            prefix = "app.rag.redis",
            name = "initialize-documents",
            havingValue = "true"
    )
    ApplicationRunner loadKnowledgeBaseIntoRedis(
            RedisVectorStore redisVectorStore,
            LoveAppDocumentLoader documentLoader) {

        return new ApplicationRunner() {
            @Override
            public void run(ApplicationArguments args) {
                List<Document> sourceDocuments = documentLoader.loadMarkdowns();
                List<Document> documentsWithStableIds = stableIds(sourceDocuments);
                for(int start=0;start<=documentsWithStableIds.size();start+=EMBEDDING_BATCH_SIZE){
                        int end=Math.min(start+EMBEDDING_BATCH_SIZE,documentsWithStableIds.size());
                        List<Document> batch=List.copyOf(documentsWithStableIds.subList(start, end));
                        redisVectorStore.add(batch);
                }
            }
        };
    }
    /**
     * 给载入到redis向量库的文档生成稳定ID，避免重复插入相同文档
     * @param sourceDocuments
     * @return
     */
    private static List<Document> stableIds(List<Document> sourceDocuments) {
        Map<String, Integer> chunkNumbers = new HashMap<>();
        List<Document> result = new ArrayList<>(sourceDocuments.size());

        for (Document document : sourceDocuments) {
            String filename = String.valueOf(
                    document.getMetadata().getOrDefault("filename", "unknown")
            );
            //生成序号
            int chunkNumber = chunkNumbers.merge(filename, 1, Integer::sum);
            String stableKey = filename + "#" + chunkNumber;
            String stableId = UUID.nameUUIDFromBytes(
                    stableKey.getBytes(StandardCharsets.UTF_8)
            ).toString();

            result.add(new Document(
                    stableId,
                    document.getText(),
                    document.getMetadata()
            ));
        }

        return result;
    }
}
