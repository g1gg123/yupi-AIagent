package com.yupi.yuaiagent.interaction;

/**
 * 抽象的人机交互输入渠道。
 * <p>
 * AskHuman 工具只依赖此接口，不依赖具体的输入来源（控制台、WebSocket、SSE 等）。
 */
public interface HumanInputProvider {

    /**
     * 显示问题并等待用户回答。
     *
     * @param question 向用户展示的问题
     * @return 用户的回答
     * @throws HumanInputException 用户取消、超时或输入渠道不可用
     */
    String ask(String question);
}
