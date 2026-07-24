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
            assertThat(cloudAdvisorCalled.get()).isTrue();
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
