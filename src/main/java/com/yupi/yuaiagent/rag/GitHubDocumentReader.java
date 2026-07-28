package com.yupi.yuaiagent.rag;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.kohsuke.github.GHContent;
import org.kohsuke.github.GHRepository;
import org.kohsuke.github.GitHub;
import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentReader;
import org.springframework.boot.autoconfigure.couchbase.CouchbaseProperties.Io;
import org.springframework.util.StringUtils;

public final class GitHubDocumentReader implements DocumentReader {
    private static final Set<String> TEXT_EXTENSIONS=Set.of(
        "md", "txt", "adoc",
        "java", "kt", "kts", "py", "go", "rs",
        "js", "jsx", "ts", "tsx", "vue",
        "xml", "json", "yaml", "yml",
        "properties", "sql", "sh", "ps1"
    );
    
    private final GHRepository repository;
    private final String repositoryName;
    private final String ref;
    private final String rootPath;
    private final long maxFileBytes;

    public GitHubDocumentReader(GitHub github,String repositoryName,String ref,String rootPath,long maxFileBytes) throws IOException{
        this.repositoryName = repositoryName;
        this.repository = github.getRepository(repositoryName);

        // 不硬编码 main，优先使用仓库实际默认分支
        this.ref = StringUtils.hasText(ref)
                ? ref
                : repository.getDefaultBranch();

        this.rootPath = rootPath == null ? "" : rootPath;
        this.maxFileBytes = maxFileBytes;
    }

    @Override
    public List<Document> get(){
        try{
            List<Document> documents=new ArrayList<>();
            List<GHContent> rootContents=repository.getDirectoryContent(rootPath,ref);
            for(GHContent content:rootContents){
                scan(content,documents);
            }
            return documents;
        }
        catch(IOException e){
            throw new UncheckedIOException(
                    "读取 GitHub 仓库失败："
                            + repositoryName + "@" + ref,
                    e
            );
        }
    }

    /**
     * 扫描仓库文件
     * @param content
     * @param documents
     * @throws IOException
     */
    private void scan(GHContent content,List<Document> documents) throws IOException{
        if (content.isDirectory()) {
            List<GHContent> children =
                    repository.getDirectoryContent(
                            content.getPath(),
                            ref
                    );

            for (GHContent child : children) {
                scan(child, documents);
            }

            return;
        }

        if (!content.isFile() || !shouldRead(content)) {
            return;
        }

        documents.add(readFile(content));
    }
    
    /**
     * 判断是否应该读取文件
     * @param content
     * @return
     */
    private boolean shouldRead(GHContent content) {
        long size = content.getSize();

        if (size <= 0 || size > maxFileBytes) {
            return false;
        }

        String extension = extensionOf(content.getName());
        return TEXT_EXTENSIONS.contains(extension);
    }
    
    /**
     * 读取文件
     * @param file
     * @return
     * @throws IOException
     */
    private Document readFile(GHContent file) throws IOException {

        String text;

        try (InputStream inputStream = file.read()) {
            text = new String(
                    inputStream.readAllBytes(),
                    StandardCharsets.UTF_8
            );
        }

        String sourceKey = repositoryName
                + "@"
                + ref
                + ":"
                + file.getPath();

        // 不包含 SHA，使同一路径更新后仍保持相同 ID
        String documentId = UUID.nameUUIDFromBytes(
                sourceKey.getBytes(StandardCharsets.UTF_8)
        ).toString();

        Map<String, Object> metadata = new HashMap<>();

        metadata.put("source_type", "github");
        metadata.put("document_kind", "repository_file");
        metadata.put("repository", repositoryName);
        metadata.put("ref", ref);
        metadata.put("file_path", file.getPath());
        metadata.put("file_name", file.getName());
        metadata.put("file_extension", extensionOf(file.getName()));
        metadata.put("github_sha", file.getSha());
        metadata.put("file_size", file.getSize());

        putIfNotNull(
                metadata,
                "source",
                file.getHtmlUrl()
        );

        putIfNotNull(
                metadata,
                "github_download_url",
                file.getDownloadUrl()
        );

        return new Document(
                documentId,
                text,
                metadata
        );
    }

    private static String extensionOf(String filename) {
        String normalized = filename.toLowerCase(Locale.ROOT);
        int dotIndex = normalized.lastIndexOf('.');

        return dotIndex < 0
                ? ""
                : normalized.substring(dotIndex + 1);
    }

    private static void putIfNotNull(
            Map<String, Object> metadata,
            String key,
            Object value) {

        if (value != null) {
            metadata.put(key, value);
        }
    }

}
