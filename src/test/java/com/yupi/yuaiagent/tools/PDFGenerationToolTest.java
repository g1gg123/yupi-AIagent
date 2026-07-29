package com.yupi.yuaiagent.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import com.yupi.yuaiagent.constant.FileConstant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.RandomAccessFile;

/**
 * PDFGenerationTool 单元测试
 */
class PDFGenerationToolTest {

    private static final File PDF_DIR = FileUtil.file(FileConstant.FILE_SAVE_DIR, "pdf");

    private final String testFileName = "pdf-test-" + IdUtil.simpleUUID() + ".pdf";

    private final PDFGenerationTool pdfGenerationTool = new PDFGenerationTool();

    @Test
    void shouldGeneratePdfWithChineseContent() throws Exception {
        String result = pdfGenerationTool.generatePDF(testFileName, "你好，PDF 生成工具");

        Assertions.assertTrue(result.startsWith("PDF generated successfully to:"));
        File targetFile = FileUtil.file(PDF_DIR, testFileName);
        Assertions.assertTrue(FileUtil.isFile(targetFile));
        Assertions.assertTrue(targetFile.length() > 0);

        // 校验文件头为合法的 PDF 标识
        try (RandomAccessFile raf = new RandomAccessFile(targetFile, "r")) {
            byte[] header = new byte[5];
            raf.readFully(header);
            Assertions.assertEquals("%PDF-", new String(header));
        }
    }

    @AfterEach
    void tearDown() {
        File targetFile = FileUtil.file(PDF_DIR, testFileName);
        if (FileUtil.exist(targetFile)) {
            FileUtil.del(targetFile);
        }
    }
}
