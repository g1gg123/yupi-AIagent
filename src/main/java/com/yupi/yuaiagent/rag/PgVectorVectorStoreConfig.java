package com.yupi.yuaiagent.rag;

import static org.springframework.ai.vectorstore.pgvector.PgVectorStore.PgDistanceType.COSINE_DISTANCE;
import static org.springframework.ai.vectorstore.pgvector.PgVectorStore.PgIndexType.HNSW;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import jakarta.annotation.Resource;

import java.util.List;

@Configuration
@ConditionalOnProperty(
        prefix = "app.rag.pgvector",
        name = "enabled",
        havingValue = "true"
)
public class PgVectorVectorStoreConfig {

    @Resource
    private LoveAppDocumentLoader loveAppDocumentLoader;
    
    @Resource
    private MyKeywordEnricher myKeywordEnricher;

    @Bean
    public VectorStore PgVectorVectorStore(JdbcTemplate jdbcTemplate, @Qualifier("dashscopeEmbeddingModel") EmbeddingModel dashScopeEmbeddingModel){
        VectorStore vectorStore = PgVectorStore.builder(jdbcTemplate, dashScopeEmbeddingModel)
                .dimensions(1536)
                .distanceType(COSINE_DISTANCE)
                .indexType(HNSW)
                .initializeSchema(true)
                .schemaName("public")
                .vectorTableName("vector_store")
                .maxDocumentBatchSize(10000)
                .build();

        //加载本地文档
        List<Document> documents=loveAppDocumentLoader.loadMarkdowns();

        //加载github文档
        //List<Document> documents=loveAppDocumentLoader.loadGitHubDocuments();

        //自动补充元数据
        List<Document> enrichiDocuments=myKeywordEnricher.enrichDocuments(documents);


        vectorStore.add(enrichiDocuments);
        return vectorStore;
        
    }

}
