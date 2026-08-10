package com.yupi.yuaiagent.tools;

import cn.hutool.core.io.FileUtil;
import com.itextpdf.io.image.ImageData;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.Rectangle;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.Paragraph;
import com.yupi.yuaiagent.constant.FileConstant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * PDF 生成工具类
 * 基于 iText 生成包含中文内容的 PDF 文件，支持在正文的 {{image:n}} 占位符处嵌入本地或网络图片
 */
@Slf4j
public class PDFGenerationTool {

    private static final File PDF_DIR = FileUtil.file(FileConstant.FILE_SAVE_DIR, "pdf");

    /**
     * 内置中文字体：STSong-Light + UniGB-UCS2-H 编码，无需外部字体文件
     */
    private static final String CHINESE_FONT_NAME = "STSong-Light";
    private static final String CHINESE_FONT_ENCODING = "UniGB-UCS2-H";

    /**
     * 正文中的图片占位符，例如 {{image:0}}，索引从 0 开始
     */
    private static final Pattern IMAGE_PLACEHOLDER = Pattern.compile("\\{\\{image:(\\d+)}}");

    /**
     * 带有协议前缀的 URL，例如 https://、ftp://
     */
    private static final Pattern URL_SCHEME = Pattern.compile("^[a-zA-Z][a-zA-Z0-9+.-]*://");

    private static final int CONNECT_TIMEOUT_MILLIS = 5_000;
    private static final int READ_TIMEOUT_MILLIS = 10_000;

    /**
     * 单张远程图片最大 10 MiB，避免无界占用内存
     */
    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;

    /**
     * 生成包含指定内容的 PDF 文件（普通 Java 兼容重载，仅三参数方法注册为 Spring AI 工具）
     *
     * @param fileName 保存的文件名
     * @param content  写入 PDF 的内容
     * @return 生成结果提示，成功时包含保存路径
     */
    public String generatePDF(String fileName, String content) {
        return generatePDF(fileName, content, List.of());
    }

    /**
     * 生成包含指定内容的 PDF 文件，正文中可用 {{image:n}} 占位符按零起始索引引用图片
     *
     * @param fileName     保存的文件名
     * @param content      写入 PDF 的内容，使用 {{image:n}} 在对应位置嵌入第 n 张图片
     * @param imageSources 图片来源列表，支持本地文件路径或 HTTP/HTTPS 图片 URL
     * @return 生成结果提示，成功时包含保存路径
     */
    @Tool(description = "Generate a PDF file with given content, embedding images at {{image:n}} placeholders in the content")
    public String generatePDF(
            @ToolParam(description = "Name of the file to save the generated PDF") String fileName,
            @ToolParam(description = "Content to be included in the PDF; insert {{image:n}} (zero-based) where the n-th image should appear") String content,
            @ToolParam(description = "Image sources referenced by {{image:n}} placeholders; each item is a local file path or an HTTP/HTTPS image URL", required = false) List<String> imageSources) {
        File targetFile = FileUtil.file(PDF_DIR, fileName);
        // PdfWriter 不会自动创建父目录，需要提前创建
        FileUtil.mkdir(PDF_DIR);
        // try-with-resources 依次关闭 Document / PdfDocument / PdfWriter
        try (PdfWriter writer = new PdfWriter(targetFile);
             PdfDocument pdfDocument = new PdfDocument(writer);
             Document document = new Document(pdfDocument)) {
            // 使用内置中文字体，保证中文内容正常显示
            PdfFont chineseFont = PdfFontFactory.createFont(CHINESE_FONT_NAME, CHINESE_FONT_ENCODING);
            writeContentWithImages(document, content == null ? "" : content,
                    imageSources == null ? List.of() : imageSources, chineseFont);
            return "PDF generated successfully to: " + targetFile.getAbsolutePath();
        } catch (Exception e) {
            log.error("Error generating PDF {}", targetFile.getAbsolutePath(), e);
            return "Error generating PDF: " + e.getMessage();
        }
    }

    /**
     * 按 {{image:n}} 占位符顺序，把文本段落和图片依次写入文档
     */
    private void writeContentWithImages(Document document, String content, List<String> imageSources, PdfFont font) {
        boolean wroteAnything = false;
        Matcher matcher = IMAGE_PLACEHOLDER.matcher(content);
        int lastEnd = 0;
        while (matcher.find()) {
            wroteAnything |= addTextParagraph(document, content.substring(lastEnd, matcher.start()), font);
            addImageOrFailureNotice(document, imageSources, Integer.parseInt(matcher.group(1)), font);
            wroteAnything = true;
            lastEnd = matcher.end();
        }
        wroteAnything |= addTextParagraph(document, content.substring(lastEnd), font);
        // 完全空的内容也保留一个空段落，维持纯文本场景的旧行为
        if (!wroteAnything) {
            document.add(new Paragraph("").setFont(font));
        }
    }

    private boolean addTextParagraph(Document document, String text, PdfFont font) {
        if (text.isEmpty()) {
            return false;
        }
        document.add(new Paragraph(replaceUnsupportedGlyphs(text, font)).setFont(font));
        return true;
    }

    private String replaceUnsupportedGlyphs(String text, PdfFont font) {
        StringBuilder normalized = new StringBuilder(text.length());
        Set<String> unsupportedCodePoints = new LinkedHashSet<>();
        int replacementCount = 0;
        for (int offset = 0; offset < text.length();) {
            int codePoint = text.codePointAt(offset);
            if (isLayoutControl(codePoint) || font.containsGlyph(codePoint)) {
                normalized.appendCodePoint(codePoint);
            } else {
                normalized.append('*');
                unsupportedCodePoints.add(String.format(Locale.ROOT, "U+%04X", codePoint));
                replacementCount++;
            }
            offset += Character.charCount(codePoint);
        }
        if (replacementCount > 0) {
            log.warn("Replaced {} unsupported PDF glyph(s): {}", replacementCount, unsupportedCodePoints);
        }
        return normalized.toString();
    }

    private boolean isLayoutControl(int codePoint) {
        return codePoint == '\n' || codePoint == '\r' || codePoint == '\t';
    }

    /**
     * 尝试把指定索引的图片写入文档；任何单张图片的失败都只写入提示文本，不中止整个 PDF
     */
    private void addImageOrFailureNotice(Document document, List<String> imageSources, int index, PdfFont font) {
        try {
            ImageData imageData = loadImageData(imageSources, index);
            Image image = new Image(imageData);
            scaleToFitPage(document, image);
            document.add(image);
        } catch (Exception e) {
            log.warn("Failed to load PDF image at index {}: {}", index, e.getMessage());
            document.add(new Paragraph("图片加载失败（索引 " + index + "）").setFont(font));
        }
    }

    private ImageData loadImageData(List<String> imageSources, int index) throws IOException {
        if (index < 0 || index >= imageSources.size()) {
            throw new IllegalArgumentException("image index out of range: " + index);
        }
        String source = imageSources.get(index);
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("blank image source");
        }
        String lowerCaseSource = source.toLowerCase(Locale.ROOT);
        if (lowerCaseSource.startsWith("http://") || lowerCaseSource.startsWith("https://")) {
            return ImageDataFactory.create(downloadImage(source));
        }
        if (URL_SCHEME.matcher(source).find()) {
            throw new IllegalArgumentException("only HTTP/HTTPS image URLs are supported: " + source);
        }
        File imageFile = FileUtil.file(source);
        if (!FileUtil.isFile(imageFile) || !imageFile.canRead()) {
            throw new IllegalArgumentException("local image file not found or unreadable: " + source);
        }
        return ImageDataFactory.create(imageFile.getAbsolutePath());
    }

    /**
     * 下载远程图片，限制连接/读取超时和最大字节数
     */
    private byte[] downloadImage(String url) throws IOException {
        HttpURLConnection connection;
        try {
            connection = (HttpURLConnection) new URI(url).toURL().openConnection();
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("invalid image URL: " + url, e);
        }
        connection.setConnectTimeout(CONNECT_TIMEOUT_MILLIS);
        connection.setReadTimeout(READ_TIMEOUT_MILLIS);
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("unexpected HTTP status " + status + " for " + url);
            }
            try (InputStream inputStream = connection.getInputStream()) {
                return readAtMost(inputStream, MAX_IMAGE_BYTES);
            }
        } finally {
            connection.disconnect();
        }
    }

    private byte[] readAtMost(InputStream inputStream, long maxBytes) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = inputStream.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new IOException("image exceeds size limit of " + maxBytes + " bytes");
            }
            outputStream.write(buffer, 0, read);
        }
        return outputStream.toByteArray();
    }

    /**
     * 将图片等比缩小到页面可用宽高内，小于页面的图片保持原尺寸
     */
    private void scaleToFitPage(Document document, Image image) {
        Rectangle pageSize = document.getPdfDocument().getDefaultPageSize();
        float availableWidth = pageSize.getWidth() - document.getLeftMargin() - document.getRightMargin();
        float availableHeight = pageSize.getHeight() - document.getTopMargin() - document.getBottomMargin();
        if (image.getImageWidth() > availableWidth || image.getImageHeight() > availableHeight) {
            // scaleToFit 保持原始纵横比
            image.scaleToFit(availableWidth, availableHeight);
        }
    }
}
