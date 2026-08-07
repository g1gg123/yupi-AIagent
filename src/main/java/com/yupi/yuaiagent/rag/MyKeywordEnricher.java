package com.yupi.yuaiagent.rag;

import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.model.transformer.KeywordMetadataEnricher;
import org.springframework.stereotype.Component;

import org.springframework.ai.chat.model.ChatModel;

import jakarta.annotation.Resource;

@Component
public class MyKeywordEnricher {
    @Resource
    private ChatModel dashscopeChatModel;
    
    public List<Document> enrichDocuments(List<Document> documents){
        KeywordMetadataEnricher enricher=new KeywordMetadataEnricher(dashscopeChatModel,5);
        return enricher.apply(documents);
    }
}
