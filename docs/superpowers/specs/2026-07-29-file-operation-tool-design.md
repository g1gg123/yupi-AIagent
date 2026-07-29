# 文件操作工具设计

## 目标

在 `FileOperationTool` 中实现文件写入和文件读取两个函数，并提供对应的 JUnit 5 单元测试。

生产代码只使用项目已有的 Spring AI 和 Hutool：

- 使用 Spring AI `@Tool` 暴露工具函数；
- 使用 Hutool `FileUtil` 完成文件写入、存在性判断和文件读取；
- 使用 Hutool `StrUtil` 完成空白文件名判断和空字符串返回。

## 行为设计

### 写入文件

`writeToFile(String content, String fileName)` 将内容以 UTF-8 编码写入
`FileConstant.FILE_SAVE_DIR/file/<fileName>`。

- 目标目录不存在时由 Hutool 自动创建；
- 目标文件已存在时覆盖原内容；
- 保持当前 `void` 返回类型和 `@Tool` 注解。

### 读取文件

`readFromFile(String fileName)` 从同一目录以 UTF-8 编码读取内容。

- 文件名为空、空白或 `null` 时返回空字符串；
- 文件不存在时返回空字符串；
- 文件存在时返回完整文本内容；
- 保持当前 `String` 返回类型和 `@Tool` 注解。

## 测试设计

使用项目已有的 JUnit 5 编写 `FileOperationToolTest`，并使用 Hutool 准备和清理文件。

测试覆盖：

1. 写入并读取 UTF-8 文本；
2. 再次写入同名文件时覆盖原内容；
3. 读取不存在的文件时返回空字符串；
4. 读取空白文件名时返回空字符串。

每个测试使用独立文件名，并在测试后删除测试文件，避免测试之间相互影响。

## 范围限制

- 不引入其他文件操作库；
- 不增加 Spring Bean、配置项或构造器注入；
- 不改变文件保存目录和现有公开方法签名；
- 不处理文件名路径穿越等额外安全策略，因为这不在当前需求范围内。
