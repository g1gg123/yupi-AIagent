package com.yupi.yuaiagent.tools;

import com.yupi.yuaiagent.interaction.HumanInputProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * 向用户提问的人机交互工具。
 * <p>
 * 当智能体缺少完成任务所需的关键信息，或需要用户确认时调用此工具。
 */
public final class AskHumanTool {

    private final HumanInputProvider humanInputProvider;

    public AskHumanTool(HumanInputProvider humanInputProvider) {
        this.humanInputProvider = humanInputProvider;
    }

    @Tool(
            name = "askHuman",
            description = """
                    Ask the user one specific question when required information
                    is missing, ambiguous, or requires user confirmation.
                    Do not use this tool for information that can be obtained
                    safely from another available tool.
                    """)
    public String askHuman(
            @ToolParam(description = "A concise, concrete question for the user")
            String question) {

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("question must not be blank");
        }

        String answer = humanInputProvider.ask(question.strip());
        return "用户回答：" + answer;
    }
}
