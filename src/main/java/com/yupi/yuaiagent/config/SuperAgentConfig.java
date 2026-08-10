package com.yupi.yuaiagent.config;

import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.yupi.yuaiagent.agent.LovePlanningAgentFactory;
import com.yupi.yuaiagent.flow.AgentPlanStepExecutor;
import com.yupi.yuaiagent.flow.LlmPlanningService;
import com.yupi.yuaiagent.flow.PlanStepExecutor;
import com.yupi.yuaiagent.flow.PlanningFlow;
import com.yupi.yuaiagent.flow.PlanningService;
import com.yupi.yuaiagent.tools.ToolSets;

/**
 * 第八章：把循环检测、AskHuman、MCP 工具、领域 Agent、PlanningFlow
 * 组装成完整的超级智能体。
 * 各层只负责一件事，通过组合获得能力，而不是一个万能类。
 */
@Configuration
public class SuperAgentConfig {

    /**
     * 候选工具 = 本地 allTools（含 AskHuman）+ MCP Provider 提供的外部工具。
     * 默认 profile 未启用 MCP 客户端时退化为仅本地工具；
     * 启用方式见 application.yml 中的 spring.ai.mcp.client.stdio 配置。
     */
    @Bean
    ToolCallback[] superAgentCandidateTools(
            @Qualifier("allTools") ToolCallback[] localTools,
            ObjectProvider<SyncMcpToolCallbackProvider> mcpToolProvider) {

        SyncMcpToolCallbackProvider provider = mcpToolProvider.getIfAvailable();
        ToolCallback[] mcpTools = provider == null
                ? new ToolCallback[0]
                : provider.getToolCallbacks();
        return ToolSets.merge(localTools, mcpTools);
    }

    /**
     * Factory 每次创建新的 LovePlanningAgent。
     * 循环检测器和恢复次数属于新实例，不跨用户共享。
     */
    @Bean
    LovePlanningAgentFactory lovePlanningAgentFactory(
            @Qualifier("superAgentCandidateTools") ToolCallback[] candidateTools,
            ChatModel dashscopeChatModel) {

        return new LovePlanningAgentFactory(candidateTools, dashscopeChatModel);
    }

    /**
     * 组装PlanningFlow
     */
    @Bean
    PlanningService planningService(
            ChatModel dashscopeChatModel,
            ObjectMapper objectMapper) {

        ChatClient plannerChatClient = ChatClient.builder(
                dashscopeChatModel).build();
        return new LlmPlanningService(plannerChatClient, objectMapper);
    }

    @Bean
    PlanStepExecutor planStepExecutor(
            LovePlanningAgentFactory loveAgentFactory) {

        return new AgentPlanStepExecutor(Map.of(
                "lovePlanningAgent", loveAgentFactory::create));
    }

    @Bean
    PlanningFlow planningFlow(
            PlanningService planningService,
            PlanStepExecutor planStepExecutor) {

        return new PlanningFlow(
                planningService,
                planStepExecutor,
                20, // 整个计划最多执行 20 次步骤
                1,  // 每一步最多额外重试 1 次
                2); // 最多重新规划 2 次
    }
}
