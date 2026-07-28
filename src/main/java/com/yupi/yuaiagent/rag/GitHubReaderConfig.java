package com.yupi.yuaiagent.rag;

import java.io.IOException;

import org.kohsuke.github.GitHub;
import org.kohsuke.github.GitHubBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GitHubReaderConfig {
    @Bean
    public GitHub gitHub(@Value("${github.reader.token}") String token) throws IOException {
        return new GitHubBuilder()
                .withOAuthToken(token)
                .build();
    }

    @Bean
    public GitHubDocumentReader gitHubDocumentReader(
            GitHub gitHub,
            @Value("${github.reader.repository}")
            String repository,
            @Value("${github.reader.ref:}")
            String ref,
            @Value("${github.reader.root-path:}")
            String rootPath,
            @Value("${github.reader.max-file-bytes:524288}")
            long maxFileBytes) throws IOException {

        return new GitHubDocumentReader(
                gitHub,
                repository,
                ref,
                rootPath,
                maxFileBytes
        );
    }
}
