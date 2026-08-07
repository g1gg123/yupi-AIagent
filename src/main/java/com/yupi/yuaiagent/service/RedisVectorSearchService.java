package com.yupi.yuaiagent.service;

import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.stereotype.Service;

@Service
public class RedisVectorSearchService {

    private final RedisVectorStore redisVectorStore;

    public RedisVectorSearchService(RedisVectorStore redisVectorStore) {
        this.redisVectorStore = redisVectorStore;
    }

    public List<Document> search(String query) {
        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(5)
                .similarityThreshold(0.5)
                .build();

        return redisVectorStore.similaritySearch(request);
    }
}