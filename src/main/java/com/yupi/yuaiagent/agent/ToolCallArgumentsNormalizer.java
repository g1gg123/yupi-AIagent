package com.yupi.yuaiagent.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import java.util.List;

/**
 * Normalizes model-generated tool arguments into a strict JSON object string.
 */
final class ToolCallArgumentsNormalizer {

    private final ObjectMapper objectMapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    String normalize(String arguments) {
        if (arguments == null || arguments.isBlank()) {
            throw new IllegalArgumentException("Tool call arguments must be a JSON object");
        }

        String candidate = arguments.strip();
        JsonProcessingException originalFailure;
        try {
            return normalizeObject(candidate);
        } catch (JsonProcessingException e) {
            originalFailure = e;
        }

        while (candidate.endsWith("}")) {
            candidate = candidate.substring(0, candidate.length() - 1).stripTrailing();
            try {
                return normalizeObject(candidate);
            } catch (JsonProcessingException ignored) {
                // Only redundant trailing right braces are safe to remove automatically.
            }
        }

        throw new IllegalArgumentException(
                "Tool call arguments are not a valid JSON object",
                originalFailure);
    }

    ChatResponse normalize(ChatResponse response) {
        List<Generation> normalizedGenerations = response.getResults().stream()
                .map(this::normalizeGeneration)
                .toList();
        return new ChatResponse(normalizedGenerations, response.getMetadata());
    }

    private Generation normalizeGeneration(Generation generation) {
        AssistantMessage output = generation.getOutput();
        if (output.getToolCalls().isEmpty()) {
            return generation;
        }

        List<AssistantMessage.ToolCall> normalizedCalls = output.getToolCalls().stream()
                .map(toolCall -> new AssistantMessage.ToolCall(
                        toolCall.id(),
                        toolCall.type(),
                        toolCall.name(),
                        normalize(toolCall.arguments())))
                .toList();
        AssistantMessage normalizedMessage = AssistantMessage.builder()
                .content(output.getText())
                .properties(output.getMetadata())
                .media(output.getMedia())
                .toolCalls(normalizedCalls)
                .build();
        return new Generation(normalizedMessage, generation.getMetadata());
    }

    private String normalizeObject(String candidate) throws JsonProcessingException {
        JsonNode node = objectMapper.readTree(candidate);
        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException("Tool call arguments must be a JSON object");
        }
        return objectMapper.writeValueAsString(node);
    }
}
