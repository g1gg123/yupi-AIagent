# PDF 图片占位符设计

## 目标

扩展 `PDFGenerationTool`，让 Spring AI 的 `generatePDF` 工具除正文外还能接收本地图片路径或 HTTP/HTTPS 图片 URL，并在正文的 `{{image:n}}` 占位符位置真正嵌入图片。

现有两参数 Java 调用继续可用；没有图片时保持当前纯文本 PDF 行为。

## 接口设计

暴露给模型的工具方法使用以下参数：

```java
generatePDF(String fileName, String content, List<String> imageSources)
```

- `fileName`：输出 PDF 文件名；
- `content`：正文，使用零起始的 `{{image:n}}` 引用图片；
- `imageSources`：本地文件路径或 HTTP/HTTPS URL 列表。

示例：

```json
{
  "fileName": "guide.pdf",
  "content": "外滩夜景：\n{{image:0}}\n\n豫园：\n{{image:1}}",
  "imageSources": [
    "https://example.com/bund.jpg",
    "C:/images/yuyuan.png"
  ]
}
```

保留 `generatePDF(String fileName, String content)` 作为普通 Java 兼容重载，该方法委托给三参数实现并传入空图片列表。仅三参数方法使用 `@Tool`，避免 Spring AI 注册两个同名工具。

## 组件与数据流

1. 使用正则表达式按出现顺序查找 `{{image:n}}`。
2. 将占位符之前的文本作为 `Paragraph` 写入。
3. 用索引从 `imageSources` 取得图片来源：
   - 本地路径直接交给 `ImageDataFactory`；
   - URL 仅接受 HTTP/HTTPS，并下载为字节后交给 `ImageDataFactory`。
4. 将 `ImageData` 包装为 `Image`，限制到页面可用宽高内并保持原始纵横比，然后写入占位符位置。
5. 继续处理后续文本和占位符，最后写入尾部文本。

远程下载设置连接和读取超时，并限制单张图片最大为 10 MiB，避免工具线程无限等待或无界占用内存。未在正文中引用的图片不会下载或写入。

## 错误处理

单张图片出现以下情况时，不中止整个 PDF：

- 索引越界；
- 来源为空；
- 本地文件不存在或不可读；
- URL 协议不是 HTTP/HTTPS；
- 远程响应不是成功状态；
- 远程内容超过大小限制；
- 数据不是 iText 支持的图片格式。

工具在对应位置写入 `图片加载失败（索引 n）`，并继续生成其余内容。输出文件创建失败、字体创建失败等 PDF 级错误仍沿用现有行为，返回 `Error generating PDF: ...`。

本功能不改变 `STSong-Light + UniGB-UCS2-H` 字体策略，因此文本中的非 BMP emoji 仍属于独立的字体兼容问题。

## 测试设计

在 `PDFGenerationToolTest` 中使用真实的临时 PNG 和本地 HTTP 测试服务器，覆盖：

1. 原两参数方法仍可生成纯文本 PDF；
2. 本地图片在占位符位置被写入 PDF，并能从页面资源中检测到图片 XObject；
3. HTTP 图片 URL 被下载并写入 PDF；
4. 无效图片来源在 PDF 中产生失败提示，但整体生成成功；
5. 未被引用的来源不会影响生成；
6. 所有测试生成独立文件并在测试后清理。

## 范围限制

- 不解析 Markdown 图片语法；
- 不支持 `data:` URL、Base64 参数、FTP 或其他协议；
- 不添加图片标题、裁剪、旋转、浮动布局或分页模板；
- 不修改 `ResourceDownloadTool`；
- 不处理字体与 emoji 的兼容问题。
