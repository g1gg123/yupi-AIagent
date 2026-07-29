package com.yupi.yuaiagent.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import com.yupi.yuaiagent.constant.FileConstant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * FileOperationTool 单元测试
 */
class FileOperationToolTest {

    private static final File TEST_FILE_DIR = FileUtil.file(FileConstant.FILE_SAVE_DIR, "file");

    private final String testId = IdUtil.simpleUUID();

    private final String writeTestFile = "write-test-" + testId + ".txt";

    private final String readTestFile = "read-test-" + testId + ".txt";

    private final String overwriteTestFile = "overwrite-test-" + testId + ".txt";

    private final String missingTestFile = "missing-test-" + testId + ".txt";

    private final List<String> testFileNames = List.of(
            writeTestFile,
            readTestFile,
            overwriteTestFile,
            missingTestFile
    );

    private final FileOperationTool fileOperationTool = new FileOperationTool();

    @Test
    void shouldWriteUtf8ContentToFile() {
        String content = "你好，FileOperationTool";

        // writeToFile 的参数顺序为：文件名、文件内容
        fileOperationTool.writeToFile(writeTestFile, content);

        File targetFile = FileUtil.file(TEST_FILE_DIR, writeTestFile);
        Assertions.assertTrue(FileUtil.isFile(targetFile));
        Assertions.assertEquals(
                content,
                FileUtil.readString(targetFile, StandardCharsets.UTF_8)
        );
    }

    @Test
    void shouldReadUtf8ContentFromFile() {
        String content = "https://www.example.com/你好";
        File targetFile = FileUtil.file(TEST_FILE_DIR, readTestFile);
        FileUtil.writeString(content, targetFile, StandardCharsets.UTF_8);

        String result = fileOperationTool.readFromFile(readTestFile);

        Assertions.assertEquals(content, result);
    }

    @Test
    void shouldOverwriteExistingFile() {
        fileOperationTool.writeToFile(overwriteTestFile, "旧内容");

        fileOperationTool.writeToFile(overwriteTestFile, "新内容");

        Assertions.assertEquals(
                "新内容",
                fileOperationTool.readFromFile(overwriteTestFile)
        );
    }

    @Test
    void shouldReturnEmptyStringWhenFileDoesNotExist() {
        String result = fileOperationTool.readFromFile(missingTestFile);

        Assertions.assertEquals("", result);
    }

    @Test
    void shouldReturnEmptyStringWhenFileNameIsBlank() {
        Assertions.assertEquals("", fileOperationTool.readFromFile(null));
        Assertions.assertEquals("", fileOperationTool.readFromFile(""));
        Assertions.assertEquals("", fileOperationTool.readFromFile("   "));
    }

    @AfterEach
    void tearDown() {
        for (String fileName : testFileNames) {
            File testFile = FileUtil.file(TEST_FILE_DIR, fileName);
            if (FileUtil.exist(testFile)) {
                FileUtil.del(testFile);
            }
        }
    }
}
