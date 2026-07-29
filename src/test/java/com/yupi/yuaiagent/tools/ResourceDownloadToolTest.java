package com.yupi.yuaiagent.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import com.yupi.yuaiagent.constant.FileConstant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.File;

/**
 * ResourceDownloadTool 单元测试
 */
class ResourceDownloadToolTest {

    private static final File DOWNLOAD_DIR = FileUtil.file(FileConstant.FILE_SAVE_DIR, "download");

    private final String testFileName = "download-test-" + IdUtil.simpleUUID() + ".ico";

    private final ResourceDownloadTool resourceDownloadTool = new ResourceDownloadTool();

    @Test
    void shouldDownloadResourceToFile() {
        String result = resourceDownloadTool.downloadResource(
                "https://www.codefather.cn/favicon.ico", testFileName);

        Assertions.assertTrue(result.startsWith("Resource downloaded successfully to:"));
        File targetFile = FileUtil.file(DOWNLOAD_DIR, testFileName);
        Assertions.assertTrue(FileUtil.isFile(targetFile));
        Assertions.assertTrue(targetFile.length() > 0);
    }

    @Test
    void shouldReturnErrorMessageForInvalidUrl() {
        String result = resourceDownloadTool.downloadResource(
                "not-a-valid-url", testFileName);

        Assertions.assertTrue(result.startsWith("Error downloading resource:"));
    }

    @AfterEach
    void tearDown() {
        File targetFile = FileUtil.file(DOWNLOAD_DIR, testFileName);
        if (FileUtil.exist(targetFile)) {
            FileUtil.del(targetFile);
        }
    }
}
