package com.yupi.yuaiagent.rag;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.markdown.MarkdownDocumentReader;
import org.springframework.ai.reader.markdown.config.MarkdownDocumentReaderConfig;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;


/**
 * LoveApp的文档加载器
 */
@Component
@Slf4j
public class LoveAppDocumentLoader {
    
    private final ResourcePatternResolver resourcePatternResolver;

    public LoveAppDocumentLoader(ResourcePatternResolver resourcePatternResolver){
        this.resourcePatternResolver=resourcePatternResolver;
    }

    public List<Document> loadMarkdowns(){
        List<Document> allDocuments=new ArrayList<>();

        try {
            Resource[] resources= resourcePatternResolver.getResources("classpath:documents/*.md");
            for(Resource resource:resources){
                String filename=resource.getFilename();
                 MarkdownDocumentReaderConfig config = MarkdownDocumentReaderConfig.builder()
                    .withHorizontalRuleCreateDocument(true)
                    .withIncludeCodeBlock(false)
                    .withIncludeBlockquote(false)
                    .withAdditionalMetadata("filename", filename)
                    .build();
                MarkdownDocumentReader reader = new MarkdownDocumentReader(resource, config);
                allDocuments.addAll(reader.get());
            }
        } catch (IOException e) {
            log.error("加载文档失败", e);
            throw new RuntimeException("加载文档失败", e);
        }

        return allDocuments;
    }
}
