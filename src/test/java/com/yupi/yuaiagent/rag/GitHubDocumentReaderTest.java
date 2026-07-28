package com.yupi.yuaiagent.rag;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.kohsuke.github.GitHub;
import org.kohsuke.github.GitHubBuilder;
import org.springframework.ai.document.Document;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

class GitHubDocumentReaderTest {

    private static final String REPOSITORY = "g1gg123/yupi-AIagent";

    private static final String REF = "main";

    private static final String ROOT_PATH = "src/main/resources/documents";

    private static final String EXPECTED_FILE = "恋爱常见问题和回答 - 恋爱篇.md";

    private static final long MAX_FILE_BYTES = 512 * 1024;

    @Test
    @Timeout(60)
    void shouldReadDocumentsFromGitHubRepository() throws IOException {
        String token = loadTokenFromApplicationLocal();

        GitHub github = new GitHubBuilder()
                .withOAuthToken(token)
                .build();

        GitHubDocumentReader reader = new GitHubDocumentReader(
                github,
                REPOSITORY,
                REF,
                ROOT_PATH,
                MAX_FILE_BYTES
        );

        List<Document> documents = reader.get();

        printDocuments(documents);

        assertThat(documents).isNotEmpty();

        Document expectedDocument = documents.stream()
                .filter(document -> EXPECTED_FILE.equals(
                        document.getMetadata().get("file_name")
                ))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "未读取到预期文件：" + EXPECTED_FILE
                ));

        assertThat(expectedDocument.getId()).isNotBlank();
        assertThat(expectedDocument.getText())
                .contains("# 恋爱常见问题和回答 - 恋爱篇");

        Map<String, Object> metadata = expectedDocument.getMetadata();

        assertThat(metadata)
                .containsEntry("source_type", "github")
                .containsEntry("document_kind", "repository_file")
                .containsEntry("repository", REPOSITORY)
                .containsEntry("ref", REF)
                .containsEntry("file_extension", "md")
                .containsEntry(
                        "file_path",
                        ROOT_PATH + "/" + EXPECTED_FILE
                );

        assertThat(metadata.get("github_sha"))
                .asString()
                .isNotBlank();

        assertThat(metadata.get("source"))
                .isNotNull()
                .extracting(Object::toString)
                .asString()
                .contains(
                        "github.com/g1gg123/yupi-AIagent/blob/main/"
                );
    }

    private void printDocuments(List<Document> documents) {
        System.out.println();
        System.out.println(
                "GitHub 仓库共读取到 "
                        + documents.size()
                        + " 个文档"
        );

        for (Document document : documents) {
            String text = document.getText();
            String preview = text.substring(
                    0,
                    Math.min(text.length(), 200)
            );

            System.out.println(
                    "========================================"
            );
            System.out.println(
                    "文件路径："
                            + document.getMetadata()
                                      .get("file_path")
            );
            System.out.println(
                    "文件 SHA："
                            + document.getMetadata()
                                      .get("github_sha")
            );
            System.out.println(
                    "GitHub 地址："
                            + document.getMetadata()
                                      .get("source")
            );
            System.out.println("内容预览：");
            System.out.println(preview);
        }

        System.out.println(
                "========================================"
        );
    }

    private String loadTokenFromApplicationLocal() throws IOException {
        ClassPathResource resource =
                new ClassPathResource("application-local.yml");

        YamlPropertySourceLoader loader =
                new YamlPropertySourceLoader();

        return loader.load("application-local", resource)
                .stream()
                .map(PropertySource::getSource)
                .filter(Map.class::isInstance)
                .map(Map.class::cast)
                .map(properties ->
                        properties.get("github.reader.token")
                )
                .filter(Objects::nonNull)
                .map(Object::toString)
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "application-local.yml 中未配置 "
                                + "github.reader.token"
                ));
    }
}
