package com.yupi.yuaiagent.flow;

import java.util.Map;
import java.util.function.Supplier;

import com.yupi.yuaiagent.agent.ToolCallAgent;
import com.yupi.yuaiagent.agent.model.AgentState;
import com.yupi.yuaiagent.flow.model.PlanStep;

public final class AgentPlanStepExecutor implements PlanStepExecutor {

    private final Map<String, Supplier<? extends ToolCallAgent>> agentFactories;

    public AgentPlanStepExecutor(
            Map<String, Supplier<? extends ToolCallAgent>> agentFactories) {
        this.agentFactories = Map.copyOf(agentFactories);
    }

    @Override
    public String execute(PlanStep step, String completedContext) {
        Supplier<? extends ToolCallAgent> factory =
                agentFactories.get(step.getAgentName());
        if (factory == null) {
            throw new PlanningException(
                    "Unknown agent: " + step.getAgentName());
        }

        ToolCallAgent agent = factory.get();
        String taskPrompt = """
                你正在执行总计划中的一个步骤。

                当前步骤：
                %s

                已完成步骤及结果：
                %s

                只完成当前步骤。不要擅自重复已经完成的步骤。
                """.formatted(step.getDescription(), completedContext);

        String result = agent.run(taskPrompt);
        if (agent.getState() == AgentState.ERROR) {
            throw new PlanningException(
                    "Agent 执行失败：" + result);
        }
        return result;
    }
}