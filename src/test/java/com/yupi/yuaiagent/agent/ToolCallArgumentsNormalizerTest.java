package com.yupi.yuaiagent.agent;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

class ToolCallArgumentsNormalizerTest {

    private final ToolCallArgumentsNormalizer normalizer = new ToolCallArgumentsNormalizer();

    private final ObjectMapper strictMapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    @Test
    void shouldRemoveRedundantTrailingRightBrace() throws Exception {
        String normalized = normalizer.normalize(
                "{\"fileName\":\"a.html\",\"content\":\"x\"}}");

        JsonNode json = strictMapper.readTree(normalized);
        Assertions.assertEquals("a.html", json.get("fileName").asText());
        Assertions.assertEquals("x", json.get("content").asText());
    }

    @Test
    void shouldPreserveValidNestedObjectSemantics() throws Exception {
        String normalized = normalizer.normalize(" {\"outer\":{\"value\":1}} ");

        Assertions.assertEquals(
                strictMapper.readTree("{\"outer\":{\"value\":1}}"),
                strictMapper.readTree(normalized));
    }

    @Test
    void shouldNormalizeToolCallsAndPreserveResponseMetadata() {
        AssistantMessage.ToolCall toolCall = new AssistantMessage.ToolCall(
                "call-1",
                "function",
                "writeToFile",
                "{\"fileName\":\"a.html\",\"content\":\"x\"}}");
        AssistantMessage assistantMessage = AssistantMessage.builder()
                .content("write the file")
                .properties(Map.of("message-key", "value"))
                .toolCalls(List.of(toolCall))
                .build();
        ChatGenerationMetadata generationMetadata = ChatGenerationMetadata.builder()
                .finishReason("stop")
                .metadata("generation-key", "generation-value")
                .build();
        ChatResponseMetadata responseMetadata = ChatResponseMetadata.builder()
                .id("response-1")
                .model("qwen-plus")
                .build();
        ChatResponse response = new ChatResponse(
                List.of(new Generation(assistantMessage, generationMetadata)),
                responseMetadata);

        ChatResponse normalized = normalizer.normalize(response);

        AssistantMessage output = normalized.getResult().getOutput();
        AssistantMessage.ToolCall normalizedToolCall = output.getToolCalls().getFirst();
        Assertions.assertEquals("call-1", normalizedToolCall.id());
        Assertions.assertEquals("function", normalizedToolCall.type());
        Assertions.assertEquals("writeToFile", normalizedToolCall.name());
        Assertions.assertEquals(
                "{\"fileName\":\"a.html\",\"content\":\"x\"}",
                normalizedToolCall.arguments());
        Assertions.assertEquals("write the file", output.getText());
        Assertions.assertEquals("value", output.getMetadata().get("message-key"));
        Assertions.assertEquals("response-1", normalized.getMetadata().getId());
        Assertions.assertEquals("qwen-plus", normalized.getMetadata().getModel());
        Assertions.assertEquals("stop", normalized.getResult().getMetadata().getFinishReason());
        Assertions.assertEquals(
                "generation-value",
                normalized.getResult().getMetadata().get("generation-key"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "[]",
            "{\"name\":\"x\"",
            "{\"name\":\"x\"}garbage"
    })
    void shouldRejectArgumentsThatCannotBeSafelyNormalized(String arguments) {
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> normalizer.normalize(arguments));
    }
}
