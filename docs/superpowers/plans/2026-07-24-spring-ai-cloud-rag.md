# Spring AI Cloud RAG Implementation Plan

> 历史说明：本文记录的是最初基于 Spring AI M6 的实施过程，代码示例不再代表当前 API。项目现已迁移到 Spring AI 1.1.2、Spring AI Alibaba 1.1.2.0 兼容线；请以 `src/main` 和 `src/test` 中的实现为准。

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add an opt-in cloud RAG path backed by the Alibaba Cloud Bailian knowledge base `恋爱大师-开启meita版` while preserving the existing local `SimpleVectorStore` RAG path.

**Architecture:** A dedicated Spring configuration creates a named `RetrievalAugmentationAdvisor` from `DashScopeDocumentRetriever`, following the referenced HTML tutorial and the Spring AI M6 APIs already present in the project. `LoveApp` receives that advisor and exposes a separate `doChatWithRagCloud` method; focused unit tests remain offline, while real DashScope integration tests require an explicit system property.

**Tech Stack:** Java 21, Spring Boot 3.4.4, Spring AI 1.0.0-M6, Spring AI Alibaba 1.0.0-M6.1, JUnit 5, AssertJ

---

## File map

- Create `src/main/java/com/yupi/yuaiagent/rag/LoveAppRagCloudAdvisorConfig.java`
  - Owns DashScope cloud retriever and cloud RAG advisor construction.
- Create `src/test/java/com/yupi/yuaiagent/rag/LoveAppRagCloudAdvisorConfigTest.java`
  - Verifies Spring property binding, advisor creation, and fail-fast validation without network access.
- Create `src/test/java/com/yupi/yuaiagent/app/LoveAppCloudRagTest.java`
  - Verifies the new business method with an in-process ChatModel fake and a tracking advisor.
- Modify `src/main/resources/application.yml`
  - Stores the non-secret Bailian knowledge-base name.
- Modify `src/main/java/com/yupi/yuaiagent/app/LoveApp.java`
  - Injects the cloud advisor and exposes the separate cloud RAG method.
- Modify `src/test/java/com/yupi/yuaiagent/app/LoveAppTest.java`
  - Adds the real cloud RAG integration entry and makes external AI tests opt-in.
- Modify `src/test/java/com/yupi/yuaiagent/YuAiAgentApplicationTests.java`
  - Makes the full remote-backed Spring context test opt-in.

`pom.xml` needs no cloud-RAG dependency change: `spring-ai-alibaba-starter:1.0.0-M6.1`
already supplies `DashScopeDocumentRetriever`, and its Spring AI M6 dependency supplies
`RetrievalAugmentationAdvisor`.

The working tree already contains user-owned changes in `LoveApp.java`, `LoveAppTest.java`,
`pom.xml`, `src/main/java/com/yupi/yuaiagent/rag/`, and
`src/main/resources/documents/`. Review diffs after every task and never stage an entire
pre-modified file without separating the new hunks.

### Task 1: Configure the Bailian cloud RAG advisor

**Files:**
- Create: `src/main/java/com/yupi/yuaiagent/rag/LoveAppRagCloudAdvisorConfig.java`
- Create: `src/test/java/com/yupi/yuaiagent/rag/LoveAppRagCloudAdvisorConfigTest.java`
- Modify: `src/main/resources/application.yml`

- [ ] **Step 1: Write the failing configuration tests**

Create `src/test/java/com/yupi/yuaiagent/rag/LoveAppRagCloudAdvisorConfigTest.java`:

```java
package com.yupi.yuaiagent.rag;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.advisor.RetrievalAugmentationAdvisor;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class LoveAppRagCloudAdvisorConfigTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(LoveAppRagCloudAdvisorConfig.class)
            .withPropertyValues(
                    "spring.ai.dashscope.api-key=test-api-key",
                    "app.rag.cloud.index-name=恋爱大师-开启meita版"
            );

    @Test
    void createsCloudRagAdvisorFromConfiguration() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasBean("loveAppRagCloudAdvisor");
            assertThat(context.getBean("loveAppRagCloudAdvisor"))
                    .isInstanceOf(RetrievalAugmentationAdvisor.class);
        });
    }

    @Test
    void rejectsBlankKnowledgeIndexName() {
        contextRunner
                .withPropertyValues("app.rag.cloud.index-name= ")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(IllegalArgumentException.class)
                            .hasRootCauseMessage("app.rag.cloud.index-name must not be blank");
                });
    }
}
```

- [ ] **Step 2: Run the tests and verify RED**

Run:

```powershell
mvn -o "-Dmaven.repo.local=C:\Users\86198\.m2\repository" "-Dtest=LoveAppRagCloudAdvisorConfigTest" test
```

Expected: test compilation fails with `cannot find symbol: class LoveAppRagCloudAdvisorConfig`.
This is the expected failure because the configuration class does not exist yet.

- [ ] **Step 3: Implement the minimal cloud advisor configuration**

Create `src/main/java/com/yupi/yuaiagent/rag/LoveAppRagCloudAdvisorConfig.java`:

```java
package com.yupi.yuaiagent.rag;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.rag.DashScopeDocumentRetriever;
import com.alibaba.cloud.ai.dashscope.rag.DashScopeDocumentRetrieverOptions;
import org.springframework.ai.chat.client.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.Assert;

@Configuration
public class LoveAppRagCloudAdvisorConfig {

    private final String dashScopeApiKey;
    private final String knowledgeIndex;

    public LoveAppRagCloudAdvisorConfig(
            @Value("${spring.ai.dashscope.api-key}") String dashScopeApiKey,
            @Value("${app.rag.cloud.index-name}") String knowledgeIndex) {
        Assert.hasText(dashScopeApiKey, "spring.ai.dashscope.api-key must not be blank");
        Assert.hasText(knowledgeIndex, "app.rag.cloud.index-name must not be blank");
        this.dashScopeApiKey = dashScopeApiKey;
        this.knowledgeIndex = knowledgeIndex;
    }

    @Bean
    public Advisor loveAppRagCloudAdvisor() {
        DashScopeApi dashScopeApi = new DashScopeApi(dashScopeApiKey);
        DocumentRetriever documentRetriever = new DashScopeDocumentRetriever(
                dashScopeApi,
                DashScopeDocumentRetrieverOptions.builder()
                        .withIndexName(knowledgeIndex)
                        .build()
        );
        return RetrievalAugmentationAdvisor.builder()
                .documentRetriever(documentRetriever)
                .build();
    }
}
```

Append the following non-secret setting to `src/main/resources/application.yml`:

```yaml

app:
  rag:
    cloud:
      index-name: 恋爱大师-开启meita版
```

Do not add or copy the DashScope API Key. The existing ignored
`application-local.yml` remains the only local key source.

- [ ] **Step 4: Run the configuration tests and verify GREEN**

Run:

```powershell
mvn -o "-Dmaven.repo.local=C:\Users\86198\.m2\repository" "-Dtest=LoveAppRagCloudAdvisorConfigTest" test
```

Expected: `Tests run: 2, Failures: 0, Errors: 0` and `BUILD SUCCESS`.
No DashScope request is made because constructing the API client and advisor is local.

- [ ] **Step 5: Review the task diff**

Run:

```powershell
git diff --check
git diff -- src/main/resources/application.yml
git status --short
```

Expected: no whitespace errors; only the knowledge-base name is added to
`application.yml`; the new configuration and test files are untracked.

Because `src/main/java/com/yupi/yuaiagent/rag/` already contains user-owned untracked
work, do not create an implementation commit unless the user explicitly asks to commit
the combined RAG work.

### Task 2: Add the separate cloud RAG business method

**Files:**
- Create: `src/test/java/com/yupi/yuaiagent/app/LoveAppCloudRagTest.java`
- Modify: `src/main/java/com/yupi/yuaiagent/app/LoveApp.java`

- [ ] **Step 1: Write the failing cloud method unit test**

Create `src/test/java/com/yupi/yuaiagent/app/LoveAppCloudRagTest.java`:

```java
package com.yupi.yuaiagent.app;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.advisor.api.AdvisedRequest;
import org.springframework.ai.chat.client.advisor.api.AdvisedResponse;
import org.springframework.ai.chat.client.advisor.api.CallAroundAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAroundAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class LoveAppCloudRagTest {

    @Test
    void doChatWithRagCloudUsesCloudAdvisorAndReturnsResponse() throws Exception {
        ChatModel chatModel = prompt -> new ChatResponse(
                List.of(new Generation(new AssistantMessage("云知识库回答")))
        );
        ByteArrayResource promptResource = new ByteArrayResource(
                "test prompt".getBytes(StandardCharsets.UTF_8)
        );
        LoveApp loveApp = new LoveApp(chatModel, promptResource, promptResource);
        AtomicBoolean cloudAdvisorCalled = new AtomicBoolean(false);
        ReflectionTestUtils.setField(
                loveApp,
                "loveAppRagCloudAdvisor",
                trackingAdvisor(cloudAdvisorCalled)
        );

        String chatId = "cloud-rag-unit-" + UUID.randomUUID();
        Path memoryFile = Path.of(
                System.getProperty("user.dir"),
                "tmp",
                "chat-memory",
                chatId + ".kryo"
        );

        try {
            String answer = loveApp.doChatWithRagCloud("婚后如何改善沟通？", chatId);

            assertThat(answer).isEqualTo("云知识库回答");
            assertThat(cloudAdvisorCalled).hasValue(true);
        } finally {
            Files.deleteIfExists(memoryFile);
        }
    }

    private CallAroundAdvisor trackingAdvisor(AtomicBoolean called) {
        return new CallAroundAdvisor() {
            @Override
            public AdvisedResponse aroundCall(
                    AdvisedRequest advisedRequest,
                    CallAroundAdvisorChain chain) {
                called.set(true);
                return chain.nextAroundCall(advisedRequest);
            }

            @Override
            public String getName() {
                return "trackingCloudAdvisor";
            }

            @Override
            public int getOrder() {
                return 0;
            }
        };
    }
}
```

- [ ] **Step 2: Run the test and verify RED**

Run:

```powershell
mvn -o "-Dmaven.repo.local=C:\Users\86198\.m2\repository" "-Dtest=LoveAppCloudRagTest" test
```

Expected: test compilation fails with
`cannot find symbol: method doChatWithRagCloud(String,String)`.
The failure proves that the test exercises the missing cloud business entry.

- [ ] **Step 3: Implement the minimal cloud RAG method**

Add this import to `src/main/java/com/yupi/yuaiagent/app/LoveApp.java`:

```java
import org.springframework.ai.chat.client.advisor.api.Advisor;
```

Add this field next to the existing `loveAppVectorStore` field:

```java
@jakarta.annotation.Resource(name = "loveAppRagCloudAdvisor")
private Advisor loveAppRagCloudAdvisor;
```

Add this method immediately after the existing local `doChatWithRag` method:

```java
/**
 * 使用阿里云百炼知识库进行 RAG 查询增强。
 *
 * @param message 用户问题
 * @param chatId 会话 ID
 * @return 云知识库增强后的回答
 */
public String doChatWithRagCloud(String message, String chatId) {
    ChatResponse chatResponse = chatClient
            .prompt()
            .user(message)
            .advisors(spec -> spec
                    .param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                    .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
            .advisors(new MyLoggerAdvisor())
            .advisors(loveAppRagCloudAdvisor)
            .call()
            .chatResponse();
    String content = chatResponse.getResult().getOutput().getText();
    log.info("cloud rag content: {}", content);
    return content;
}
```

This is intentionally parallel to the HTML tutorial. It does not modify or replace the
existing `doChatWithRag` local-vector-store method.

- [ ] **Step 4: Run the unit test and verify GREEN**

Run:

```powershell
mvn -o "-Dmaven.repo.local=C:\Users\86198\.m2\repository" "-Dtest=LoveAppCloudRagTest" test
```

Expected: `Tests run: 1, Failures: 0, Errors: 0` and `BUILD SUCCESS`.
The tracking advisor is invoked, the fake ChatModel answer is returned, and no network
request is sent.

- [ ] **Step 5: Review only the newly added LoveApp hunks**

Run:

```powershell
git diff --check
git diff -- src/main/java/com/yupi/yuaiagent/app/LoveApp.java
git status --short
```

Expected: the existing local RAG diff remains intact, and the new diff adds only the
Advisor import, named field, and `doChatWithRagCloud` method. Do not stage the full
`LoveApp.java` because it contains pre-existing user changes.

### Task 3: Make real AI integration tests explicit

**Files:**
- Modify: `src/test/java/com/yupi/yuaiagent/app/LoveAppTest.java`
- Modify: `src/test/java/com/yupi/yuaiagent/YuAiAgentApplicationTests.java`

- [ ] **Step 1: Guard the existing remote-backed LoveApp integration test**

Add this import to `src/test/java/com/yupi/yuaiagent/app/LoveAppTest.java`:

```java
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
```

Add this annotation directly above `@SpringBootTest`:

```java
@EnabledIfSystemProperty(named = "runAiIntegrationTests", matches = "true")
```

Add the cloud RAG integration method before the closing class brace:

```java
@Test
void doChatWithRagCloud() {
    String chatId = UUID.randomUUID().toString();
    String message = "我已经结婚了，但是婚后关系不太亲密，该怎么办";
    String answer = loveApp.doChatWithRagCloud(message, chatId);
    Assertions.assertNotNull(answer);
}
```

- [ ] **Step 2: Guard the full Spring context test**

Replace `src/test/java/com/yupi/yuaiagent/YuAiAgentApplicationTests.java` with:

```java
package com.yupi.yuaiagent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;

@EnabledIfSystemProperty(named = "runAiIntegrationTests", matches = "true")
@SpringBootTest
class YuAiAgentApplicationTests {

    @Test
    void contextLoads() {
    }
}
```

The condition is evaluated before Spring creates the application context, so default test
runs do not initialize the local VectorStore or call DashScope embedding/chat APIs.

- [ ] **Step 3: Run the default offline test suite**

Run:

```powershell
mvn -o "-Dmaven.repo.local=C:\Users\86198\.m2\repository" test
```

Expected: `BUILD SUCCESS`; `LoveAppRagCloudAdvisorConfigTest` and
`LoveAppCloudRagTest` pass; the two Spring/DashScope integration test classes are skipped.
No real API Key, knowledge-base query, or document content is sent externally.

- [ ] **Step 4: Document the explicit real integration command without running it**

The real cloud test command is:

```powershell
mvn "-Dtest=LoveAppTest#doChatWithRagCloud" "-DrunAiIntegrationTests=true" test
```

Do not run this command automatically. It sends the test question and retrieved knowledge
content to Alibaba Cloud and may incur usage fees. Run it only after the user explicitly
authorizes that external request.

- [ ] **Step 5: Review the integration-test diff**

Run:

```powershell
git diff --check
git diff -- src/test/java/com/yupi/yuaiagent/app/LoveAppTest.java
git diff -- src/test/java/com/yupi/yuaiagent/YuAiAgentApplicationTests.java
```

Expected: both existing integration test classes are opt-in, and the only new remote test
behavior is the `doChatWithRagCloud` method. Do not stage the full `LoveAppTest.java`
because it contains pre-existing user changes.

### Task 4: Final offline verification and handoff

**Files:**
- Verify: `src/main/java/com/yupi/yuaiagent/rag/LoveAppRagCloudAdvisorConfig.java`
- Verify: `src/main/java/com/yupi/yuaiagent/app/LoveApp.java`
- Verify: `src/main/resources/application.yml`
- Verify: `src/test/java/com/yupi/yuaiagent/rag/LoveAppRagCloudAdvisorConfigTest.java`
- Verify: `src/test/java/com/yupi/yuaiagent/app/LoveAppCloudRagTest.java`
- Verify: `src/test/java/com/yupi/yuaiagent/app/LoveAppTest.java`
- Verify: `src/test/java/com/yupi/yuaiagent/YuAiAgentApplicationTests.java`

- [ ] **Step 1: Verify required symbols and configuration**

Run:

```powershell
rg -n -S "loveAppRagCloudAdvisor|doChatWithRagCloud|恋爱大师-开启meita版|runAiIntegrationTests" src
```

Expected:

- one named cloud Advisor bean in `LoveAppRagCloudAdvisorConfig`;
- one injected cloud Advisor and one `doChatWithRagCloud` implementation in `LoveApp`;
- one configured knowledge-base name in `application.yml`;
- both external integration test classes guarded by `runAiIntegrationTests`.

- [ ] **Step 2: Run the complete offline Maven test suite**

Run:

```powershell
mvn -o "-Dmaven.repo.local=C:\Users\86198\.m2\repository" test
```

Expected: `BUILD SUCCESS`, zero failures, zero errors, and no external AI integration test
execution.

- [ ] **Step 3: Check formatting and inspect all changes**

Run:

```powershell
git diff --check
git status --short
git diff -- src/main/resources/application.yml
git diff -- src/main/java/com/yupi/yuaiagent/app/LoveApp.java
git diff -- src/test/java/com/yupi/yuaiagent/app/LoveAppTest.java
git diff -- src/test/java/com/yupi/yuaiagent/YuAiAgentApplicationTests.java
```

Expected: no whitespace errors, no API Key in the diff, the original local RAG remains
present, and all user-owned pre-existing changes remain preserved.

- [ ] **Step 4: Report the unrun external verification explicitly**

Report that offline tests passed only if Step 2 exits with code 0. Report the real Bailian
integration test as **not run** unless the user separately authorizes the external request.
Include the exact opt-in command and the required property/key configuration in the handoff.
