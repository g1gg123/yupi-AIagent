# Spring AI 云知识库 RAG 设计

## 背景

当前项目已经使用 Spring AI 实现了基于 `SimpleVectorStore` 的本地 RAG。参考
`simpread-4 - RAG 知识库基础 - AI 超级智能体项目教程 - 编程导航教程.html`，
本次在保留本地 RAG 的前提下，增加基于阿里云百炼知识库的云端 RAG。

云知识库名称为 `恋爱大师-开启meita版`。名称必须按当前拼写传给百炼接口，不能使用知识库 ID。

## 目标

- 保留现有 `LoveApp.doChatWithRag()` 本地 RAG 行为。
- 新增 `LoveApp.doChatWithRagCloud(message, chatId)` 云知识库问答入口。
- 使用 Spring AI Alibaba 的 `DashScopeDocumentRetriever` 检索百炼知识库。
- 使用 Spring AI 的 `RetrievalAugmentationAdvisor` 将检索结果加入模型上下文。
- 复用现有 DashScope API Key 和聊天模型。
- 为配置装配和业务调用增加不访问外网的自动测试。

## 非目标

- 不在应用中实现文档上传、切片、索引创建或知识库管理。
- 不增加本地 RAG 与云 RAG 的自动路由或失败回退。
- 不修改现有 REST API，也不新增前端页面。
- 不在普通自动测试中调用真实 DashScope 服务。

## 方案选择

采用独立 Advisor 配置方案：

1. 新建 `LoveAppRagCloudAdvisorConfig`，集中构造云文档检索器和 RAG Advisor。
2. 将知识库名称放在应用配置中，避免硬编码在 Java 类里。
3. `LoveApp` 通过明确的 Bean 名称注入云 RAG Advisor。
4. 新增云 RAG 方法，保留原有本地 RAG 方法。

未采用的方案：

- 在每次业务调用时临时创建 Retriever：对象重复创建，且业务类与云平台配置耦合。
- 抽象本地/云端 RAG 策略框架：当前只有两个固定入口，引入策略层属于过度设计。

## 架构与组件

### `LoveAppRagCloudAdvisorConfig`

职责：

- 读取 `spring.ai.dashscope.api-key`。
- 读取 `app.rag.cloud.index-name`。
- 创建 `DashScopeApi`。
- 使用 `DashScopeDocumentRetrieverOptions.withIndexName(...)` 创建
  `DashScopeDocumentRetriever`。
- 创建名为 `loveAppRagCloudAdvisor` 的 `RetrievalAugmentationAdvisor` Bean。

这个配置类只完成对象装配，应用启动时不会主动查询知识库。

### `LoveApp`

职责：

- 保留现有 `VectorStore` 和本地 `doChatWithRag()`。
- 注入名为 `loveAppRagCloudAdvisor` 的 `Advisor`。
- 新增 `doChatWithRagCloud(message, chatId)`。
- 云 RAG 调用继续使用现有 ChatClient、聊天记忆参数和日志 Advisor。

本地和云端方法具有独立入口，调用方可以明确选择检索来源。

## 配置

非敏感的知识库名称加入 `application.yml`：

```yaml
app:
  rag:
    cloud:
      index-name: 恋爱大师-开启meita版
```

DashScope API Key 继续从现有本地配置读取：

```yaml
spring:
  ai:
    dashscope:
      api-key: ${DASHSCOPE_API_KEY}
```

真实密钥不得写入 Java 源码、设计文档或受版本控制的公共配置文件。

## 调用数据流

1. 调用方传入问题和 `chatId`。
2. `LoveApp.doChatWithRagCloud()` 创建 ChatClient 请求。
3. 消息记忆 Advisor 根据 `chatId` 加载历史对话。
4. `loveAppRagCloudAdvisor` 将问题交给 `DashScopeDocumentRetriever`。
5. Retriever 使用知识库名称 `恋爱大师-开启meita版` 从百炼检索相关切片。
6. `RetrievalAugmentationAdvisor` 将切片作为上下文加入提示词。
7. DashScope ChatModel 根据问题、历史消息和知识库上下文生成答案。
8. `LoveApp` 记录并返回答案文本。

## 错误处理

- API Key 或知识库名称未配置时，Spring 容器启动失败并保留配置异常。
- 知识库名称错误、密钥无权限、网络失败或云服务异常时，保留 DashScope
  调用异常，不静默回退到本地知识库。
- 不捕获异常后返回空字符串，避免把云配置问题伪装成正常回答。
- 日志中不得打印 API Key。

## 测试策略

### 自动测试

- 配置测试：使用测试属性和替代依赖创建应用上下文，验证
  `loveAppRagCloudAdvisor` Bean 能成功装配，且不发送网络请求。
- 业务测试：使用可控的 ChatModel/Advisor 测试替身验证
  `doChatWithRagCloud()` 返回模型内容，并验证云 Advisor 参与请求。
- 回归测试：确认原有 `doChatWithRag()` 仍然存在且本地 VectorStore 装配方式未被替换。

### 手工集成验证

使用真实 DashScope API Key 和已创建的百炼知识库运行云 RAG 测试。该验证可能发送
问题和检索内容到阿里云并产生费用，因此不作为默认 Maven 测试的一部分。

## 验收标准

- 项目能够编译。
- 默认自动测试不访问 DashScope 网络服务。
- Spring 容器中存在名为 `loveAppRagCloudAdvisor` 的 Advisor Bean。
- `LoveApp` 同时提供 `doChatWithRag()` 和 `doChatWithRagCloud()`。
- 云端方法保留聊天记忆和日志 Advisor。
- 知识库名称来自配置且值为 `恋爱大师-开启meita版`。
- API Key 未新增到受版本控制的源码或配置中。
