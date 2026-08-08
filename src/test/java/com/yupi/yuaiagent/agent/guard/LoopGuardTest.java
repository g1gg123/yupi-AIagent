package com.yupi.yuaiagent.agent.guard;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoopGuardTest {
    private final LoopGuard loopGuard = new LoopGuard(2, 10);

    @Test
    void shouldDetectRepeatedTextAfterThirdOccurrence() {
        List<Message> messages = List.of(
                new UserMessage("制定计划"),
                new AssistantMessage("继续搜索"),
                new AssistantMessage("继续搜索"),
                new AssistantMessage("继续搜索"));

        LoopSignal signal = loopGuard.detect(messages).orElseThrow();

        assertEquals(LoopSignal.Type.REPEATED_TEXT, signal.type());
        assertEquals(2, signal.previousOccurrences());
    }

    @Test
    void shouldIgnoreWhitespaceAndCaseForText() {
        List<Message> messages = List.of(
                new AssistantMessage("Search Again"),
                new AssistantMessage("  search   again "),
                new AssistantMessage("SEARCH AGAIN"));

        assertTrue(loopGuard.detect(messages).isPresent());
    }

    @Test
    void shouldDetectRepeatedToolCall() {
        AssistantMessage.ToolCall call = new AssistantMessage.ToolCall(
                "call-1", "function", "searchWeb",
                "{\"query\":\"上海约会地点\"}");

        AssistantMessage first = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(call))
                .build();
        AssistantMessage second = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(call))
                .build();
        AssistantMessage third = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(call))
                .build();

        LoopSignal signal = loopGuard.detect(
                List.of(first, second, third)).orElseThrow();

        assertEquals(LoopSignal.Type.REPEATED_TOOL_CALL, signal.type());
    }
}