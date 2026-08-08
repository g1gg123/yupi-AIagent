package com.yupi.yuaiagent.tools;

import com.yupi.yuaiagent.interaction.HumanInputException;
import com.yupi.yuaiagent.interaction.HumanInputProvider;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AskHumanToolTest {

    @Test
    void shouldReturnAnswerFromProvider() {
        HumanInputProvider fakeProvider = question -> {
            assertEquals("你的预算是多少？", question);
            return "500 元";
        };

        AskHumanTool tool = new AskHumanTool(fakeProvider);

        assertEquals("用户回答：500 元", tool.askHuman("你的预算是多少？"));
    }

    @Test
    void shouldRejectBlankQuestion() {
        AskHumanTool tool = new AskHumanTool(question -> "ignored");

        assertThrows(IllegalArgumentException.class, () -> tool.askHuman("  "));
        assertThrows(IllegalArgumentException.class, () -> tool.askHuman(null));
    }

    @Test
    void shouldPropagateProviderException() {
        HumanInputProvider fakeProvider = question -> {
            throw new HumanInputException("用户取消");
        };

        AskHumanTool tool = new AskHumanTool(fakeProvider);

        assertThrows(HumanInputException.class, () -> tool.askHuman("问题"));
    }
}
