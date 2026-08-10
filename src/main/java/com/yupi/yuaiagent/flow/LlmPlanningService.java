package com.yupi.yuaiagent.flow;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yupi.yuaiagent.flow.model.ExecutionPlan;
import com.yupi.yuaiagent.flow.model.PlanStep;
import org.springframework.ai.chat.client.ChatClient;

/**
 * 使用大模型生成JSON计划
 * 让模型输出JSON，再用 Jackson 解析
 * LlmPlanningService
 */
public final class LlmPlanningService implements PlanningService {

    private static final String SYSTEM_PROMPT = """
            你是任务规划器。把用户目标拆成少量、可验证、有顺序的步骤。
            只输出合法 JSON，不要输出 Markdown 代码块或解释。

            JSON 结构：
            {
              "goal": "最终目标",
              "steps": [
                {
                  "id": "step-1",
                  "description": "清晰、可执行的步骤",
                  "agentName": "lovePlanningAgent",
                  "status": "NOT_STARTED",
                  "result": null,
                  "lastError": null,
                  "retryCount": 0
                }
              ],
              "version": 1,
              "replanCount": 0
            }

            约束：
            1. 每一步只包含一个主要目标；
            2. 不生成已经完成的步骤；
            3. 不直接调用工具；
            4. 最多生成 8 个步骤；
            5. agentName 必须来自调用方提供的允许列表。
            """;

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;

    public LlmPlanningService(
            ChatClient chatClient,
            ObjectMapper objectMapper) {
        this.chatClient = chatClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public ExecutionPlan createPlan(String userRequest) {
        String prompt = """
                可用 Agent：lovePlanningAgent

                用户目标：
                %s
                """.formatted(userRequest);

        String json = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(prompt)
                .call()
                .content();

        return parseAndValidate(json);
    }

    @Override
    public ExecutionPlan replan(
            String userRequest,
            ExecutionPlan currentPlan,
            String failureReason) {
        try {
            String prompt = """
                    可用 Agent：lovePlanningAgent

                    原始用户目标：
                    %s

                    当前计划：
                    %s

                    失败原因：
                    %s

                    保留已经完成的结果，只重新规划未完成或被阻塞的部分。
                    新计划的 version 加 1，replanCount 加 1。
                    """.formatted(
                    userRequest,
                    objectMapper.writeValueAsString(currentPlan),
                    failureReason);

            String json = chatClient.prompt()
                    .system(SYSTEM_PROMPT)
                    .user(prompt)
                    .call()
                    .content();

            return parseAndValidate(json);
        } catch (JsonProcessingException exception) {
            throw new PlanningException("无法序列化当前计划", exception);
        }
    }

    private ExecutionPlan parseAndValidate(String json) {
        if (json == null || json.isBlank()) {
            throw new PlanningException("规划模型返回了空内容");
        }

        try {
            ExecutionPlan plan = objectMapper.readValue(
                    json, ExecutionPlan.class);
            validate(plan);
            return plan;
        } catch (JsonProcessingException exception) {
            throw new PlanningException(
                    "规划结果不是合法 JSON：" + json, exception);
        }
    }

    private void validate(ExecutionPlan plan) {
        if (plan.getGoal() == null || plan.getGoal().isBlank()) {
            throw new PlanningException("计划缺少 goal");
        }
        if (plan.getSteps() == null || plan.getSteps().isEmpty()) {
            throw new PlanningException("计划至少需要一个步骤");
        }
        if (plan.getSteps().size() > 8) {
            throw new PlanningException("计划步骤不能超过 8 个");
        }

        long distinctIds = plan.getSteps().stream()
                .map(PlanStep::getId)
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .count();
        if (distinctIds != plan.getSteps().size()) {
            throw new PlanningException("计划步骤 id 为空或重复");
        }

        boolean containsUnknownAgent = plan.getSteps().stream()
                .anyMatch(step -> !"lovePlanningAgent".equals(
                        step.getAgentName()));
        if (containsUnknownAgent) {
            throw new PlanningException("计划包含不允许的 Agent");
        }
    }
}