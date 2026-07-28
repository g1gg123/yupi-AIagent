package com.yupi.yuaiagent.rag;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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

    private final GitHubDocumentReader gitHubDocumentReader;

    public LoveAppDocumentLoader(ResourcePatternResolver resourcePatternResolver, GitHubDocumentReader gitHubDocumentReader) {

        this.resourcePatternResolver = resourcePatternResolver;

        this.gitHubDocumentReader = gitHubDocumentReader;
    }

    public List<Document> loadMarkdowns() {
        List<Document> allDocuments = new ArrayList<>();
        try {
            Resource[] resources = resourcePatternResolver.getResources("classpath:documents/*.md");
            for (Resource resource : resources) {
                String filename = resource.getFilename();

                MarkdownDocumentReaderConfig config = MarkdownDocumentReaderConfig
                                .builder()
                                .withHorizontalRuleCreateDocument(true)
                                .withIncludeCodeBlock(false)
                                .withIncludeBlockquote(false)
                                .withAdditionalMetadata(
                                       Map.of(
                                                "filename",filename,
                                                "source_type", "local",
                                                "document_kind", "love_guide",
                                                "language", "zh-CN",
                                                "visibility", "public"
                                       )
                                )
                                .build();

                MarkdownDocumentReader reader =
                        new MarkdownDocumentReader(
                                resource,
                                config
                        );

                allDocuments.addAll(reader.get());
            }
        }
        catch (IOException e) {
            log.error("加载本地文档失败", e);
            throw new RuntimeException(
                    "加载本地文档失败",
                    e
            );
        }

        return allDocuments;
    }

    public List<Document> loadGitHubDocuments() {
        log.info("开始读取 GitHub 仓库文档");

        List<Document> documents =
                gitHubDocumentReader.get();

        log.info(
                "GitHub 仓库读取完成，共读取 {} 个文件",
                documents.size()
        );

        return documents;
    }

    public List<Document> loadAllDocuments() {
        List<Document> documents =
                new ArrayList<>();

        List<Document> localDocuments =
                loadMarkdowns();

        List<Document> githubDocuments =
                loadGitHubDocuments();

        documents.addAll(localDocuments);
        documents.addAll(githubDocuments);

        log.info(
                "文档加载完成：本地 {} 个，GitHub {} 个，总计 {} 个",
                localDocuments.size(),
                githubDocuments.size(),
                documents.size()
        );

        return documents;
    }
}
