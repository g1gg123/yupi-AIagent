package com.yupi.yuaiagent.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import com.itextpdf.kernel.pdf.PdfDictionary;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfName;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.PdfStream;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import com.sun.net.httpserver.HttpServer;
import com.yupi.yuaiagent.constant.FileConstant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.imageio.ImageIO;

/**
 * PDFGenerationTool 单元测试
 */
class PDFGenerationToolTest {

    private static final File PDF_DIR = FileUtil.file(FileConstant.FILE_SAVE_DIR, "pdf");

    private final String testFileName = "pdf-test-" + IdUtil.simpleUUID() + ".pdf";

    private final PDFGenerationTool pdfGenerationTool = new PDFGenerationTool();

    /**
     * 测试产生的临时图片，tearDown 统一清理
     */
    private final List<File> tempImageFiles = new java.util.ArrayList<>();

    private HttpServer httpServer;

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

    @Test
    void shouldReplaceUnsupportedGlyphInsteadOfFailingPdfGeneration() throws Exception {
        String result = pdfGenerationTool.generatePDF(testFileName, "✨ 温馨提示：周末愉快");

        Assertions.assertTrue(result.startsWith("PDF generated successfully to:"), result);
        File targetFile = FileUtil.file(PDF_DIR, testFileName);
        try (PdfDocument pdf = new PdfDocument(new PdfReader(targetFile))) {
            String text = PdfTextExtractor.getTextFromPage(pdf.getFirstPage());
            Assertions.assertTrue(text.contains("* 温馨提示：周末愉快"), text);
        }
    }

    @Test
    void shouldEmbedLocalImageAtPlaceholder() throws Exception {
        File imageFile = createTempPng();
        String content = "前文\n{{image:0}}\n后文";

        String result = pdfGenerationTool.generatePDF(testFileName, content, List.of(imageFile.getAbsolutePath()));

        Assertions.assertTrue(result.startsWith("PDF generated successfully to:"));
        File targetFile = FileUtil.file(PDF_DIR, testFileName);
        try (PdfDocument pdf = new PdfDocument(new PdfReader(targetFile))) {
            // 占位符位置应写入真实的图片 XObject
            Assertions.assertTrue(hasImageXObject(pdf));
            // 占位符前后的文本仍然存在
            String text = PdfTextExtractor.getTextFromPage(pdf.getFirstPage());
            Assertions.assertTrue(text.contains("前文"));
            Assertions.assertTrue(text.contains("后文"));
        }
    }

    @Test
    void shouldDownloadAndEmbedHttpImage() throws Exception {
        byte[] pngBytes = createPngBytes();
        AtomicInteger hitCount = new AtomicInteger();
        startHttpServer(exchange -> {
            hitCount.incrementAndGet();
            exchange.getResponseHeaders().set("Content-Type", "image/png");
            exchange.sendResponseHeaders(200, pngBytes.length);
            try (OutputStream body = exchange.getResponseBody()) {
                body.write(pngBytes);
            }
        });
        String url = "http://127.0.0.1:" + httpServer.getAddress().getPort() + "/img.png";

        String result = pdfGenerationTool.generatePDF(testFileName, "网络图：\n{{image:0}}", List.of(url));

        Assertions.assertTrue(result.startsWith("PDF generated successfully to:"));
        Assertions.assertEquals(1, hitCount.get());
        File targetFile = FileUtil.file(PDF_DIR, testFileName);
        try (PdfDocument pdf = new PdfDocument(new PdfReader(targetFile))) {
            Assertions.assertTrue(hasImageXObject(pdf));
        }
    }

    @Test
    void shouldWriteFailureNoticeForInvalidImageSources() throws Exception {
        byte[] notAnImage = "this is not an image".getBytes();
        byte[] oversized = new byte[11 * 1024 * 1024];
        startHttpServer(exchange -> {
            String path = exchange.getRequestURI().getPath();
            if (path.endsWith("404.png")) {
                exchange.sendResponseHeaders(404, -1);
            } else if (path.endsWith("bad.png")) {
                exchange.sendResponseHeaders(200, notAnImage.length);
                try (OutputStream body = exchange.getResponseBody()) {
                    body.write(notAnImage);
                }
            } else {
                exchange.sendResponseHeaders(200, oversized.length);
                try (OutputStream body = exchange.getResponseBody()) {
                    body.write(oversized);
                }
            }
            exchange.close();
        });
        String base = "http://127.0.0.1:" + httpServer.getAddress().getPort();

        // 依次覆盖：本地文件不存在、协议非 HTTP/HTTPS、404 响应、内容超限、数据非图片、索引越界
        String content = "{{image:0}}\n{{image:1}}\n{{image:2}}\n{{image:3}}\n{{image:4}}\n{{image:5}}";
        List<String> sources = List.of(
                new File(PDF_DIR, "not-exist-" + IdUtil.simpleUUID() + ".png").getAbsolutePath(),
                "ftp://example.com/x.png",
                base + "/404.png",
                base + "/big.png",
                base + "/bad.png"
        );

        String result = pdfGenerationTool.generatePDF(testFileName, content, sources);

        Assertions.assertTrue(result.startsWith("PDF generated successfully to:"));
        File targetFile = FileUtil.file(PDF_DIR, testFileName);
        try (PdfDocument pdf = new PdfDocument(new PdfReader(targetFile))) {
            Assertions.assertFalse(hasImageXObject(pdf));
            String text = extractAllText(pdf);
            for (int i = 0; i <= 5; i++) {
                Assertions.assertTrue(text.contains("图片加载失败（索引 " + i + "）"),
                        "缺少索引 " + i + " 的失败提示，实际文本：" + text);
            }
        }
    }

    @Test
    void shouldIgnoreUnreferencedImageSources() throws Exception {
        AtomicInteger hitCount = new AtomicInteger();
        startHttpServer(exchange -> {
            hitCount.incrementAndGet();
            byte[] pngBytes = createPngBytes();
            exchange.sendResponseHeaders(200, pngBytes.length);
            try (OutputStream body = exchange.getResponseBody()) {
                body.write(pngBytes);
            }
        });
        String url = "http://127.0.0.1:" + httpServer.getAddress().getPort() + "/img.png";

        // 正文中没有任何 {{image:n}} 占位符
        String result = pdfGenerationTool.generatePDF(testFileName, "纯文本，没有引用任何图片", List.of(url));

        Assertions.assertTrue(result.startsWith("PDF generated successfully to:"));
        // 未被引用的来源不应触发下载
        Assertions.assertEquals(0, hitCount.get());
        File targetFile = FileUtil.file(PDF_DIR, testFileName);
        try (PdfDocument pdf = new PdfDocument(new PdfReader(targetFile))) {
            Assertions.assertFalse(hasImageXObject(pdf));
        }
    }

    /**
     * 生成一个真实的小 PNG 文件
     */
    private File createTempPng() throws IOException {
        File file = Files.createTempFile("pdf-test-img-", ".png").toFile();
        Files.write(file.toPath(), createPngBytes());
        tempImageFiles.add(file);
        return file;
    }

    private byte[] createPngBytes() throws IOException {
        BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                image.setRGB(x, y, 0x336699);
            }
        }
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private void startHttpServer(com.sun.net.httpserver.HttpHandler handler) throws IOException {
        httpServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        httpServer.createContext("/", handler);
        httpServer.start();
    }

    private boolean hasImageXObject(PdfDocument pdf) {
        for (int pageNo = 1; pageNo <= pdf.getNumberOfPages(); pageNo++) {
            PdfDictionary xobjects = pdf.getPage(pageNo).getResources().getResource(PdfName.XObject);
            if (xobjects == null) {
                continue;
            }
            for (PdfName name : xobjects.keySet()) {
                PdfStream stream = xobjects.getAsStream(name);
                if (stream != null && PdfName.Image.equals(stream.getAsName(PdfName.Subtype))) {
                    return true;
                }
            }
        }
        return false;
    }

    private String extractAllText(PdfDocument pdf) {
        StringBuilder sb = new StringBuilder();
        for (int pageNo = 1; pageNo <= pdf.getNumberOfPages(); pageNo++) {
            sb.append(PdfTextExtractor.getTextFromPage(pdf.getPage(pageNo)));
        }
        return sb.toString();
    }

    @AfterEach
    void tearDown() {
        File targetFile = FileUtil.file(PDF_DIR, testFileName);
        if (FileUtil.exist(targetFile)) {
            FileUtil.del(targetFile);
        }
        for (File tempImageFile : tempImageFiles) {
            FileUtil.del(tempImageFile);
        }
        if (httpServer != null) {
            httpServer.stop(0);
        }
    }
}
