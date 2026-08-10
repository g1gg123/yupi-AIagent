package com.yupi.yuaiagent.agent;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;

/**
 *  把 `LovePlanningAgent` 注册成默认单例 Bean，然后同时服务多个 HTTP 请求，会发生会话消息串线和状态竞争。
    更安全的方式是使用工厂，每次运行创建新实例：
 * LovePlanningAgentFactory
 */
public final class LovePlanningAgentFactory {

    private final ToolCallback[] candidateTools;
    private final ChatModel chatModel;

    public LovePlanningAgentFactory(
            ToolCallback[] candidateTools,
            ChatModel chatModel) {
        this.candidateTools = candidateTools.clone();
        this.chatModel = chatModel;
    }

    public LovePlanningAgent create() {
        return new LovePlanningAgent(
                candidateTools.clone(), chatModel);
    }
}