package com.yupi.yuaiagent.tools;

import cn.hutool.core.io.FileUtil;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.yupi.yuaiagent.constant.FileConstant;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.io.File;

/**
 * PDF 生成工具类
 * 基于 iText 生成包含中文内容的 PDF 文件
 */
public class PDFGenerationTool {

    private static final File PDF_DIR = FileUtil.file(FileConstant.FILE_SAVE_DIR, "pdf");

    /**
     * 内置中文字体：STSong-Light + UniGB-UCS2-H 编码，无需外部字体文件
     */
    private static final String CHINESE_FONT_NAME = "STSong-Light";
    private static final String CHINESE_FONT_ENCODING = "UniGB-UCS2-H";

    /**
     * 生成包含指定内容的 PDF 文件
     *
     * @param fileName 保存的文件名
     * @param content  写入 PDF 的内容
     * @return 生成结果提示，成功时包含保存路径
     */
    @Tool(description = "Generate a PDF file with given content")
    public String generatePDF(
            @ToolParam(description = "Name of the file to save the generated PDF") String fileName,
            @ToolParam(description = "Content to be included in the PDF") String content) {
        File targetFile = FileUtil.file(PDF_DIR, fileName);
        // PdfWriter 不会自动创建父目录，需要提前创建
        FileUtil.mkdir(PDF_DIR);
        // try-with-resources 依次关闭 Document / PdfDocument / PdfWriter
        try (PdfWriter writer = new PdfWriter(targetFile);
             PdfDocument pdfDocument = new PdfDocument(writer);
             Document document = new Document(pdfDocument)) {
            // 使用内置中文字体，保证中文内容正常显示
            PdfFont chineseFont = PdfFontFactory.createFont(CHINESE_FONT_NAME, CHINESE_FONT_ENCODING);
            document.add(new Paragraph(content).setFont(chineseFont));
            return "PDF generated successfully to: " + targetFile.getAbsolutePath();
        } catch (Exception e) {
            return "Error generating PDF: " + e.getMessage();
        }
    }
}
