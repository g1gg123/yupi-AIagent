package com.yupi.yuaiagent.agent;

import com.yupi.yuaiagent.agent.guard.LoopSignal;

/**
 * Agent 在循环恢复预算耗尽后抛出的结构化失败。
 * AgentPlanStepExecutor 将其交给 PlanningFlow，
 * 由 PlanningFlow 把步骤标记为 BLOCKED 并触发重新规划。
 */
public class AgentLoopException extends RuntimeException {

    private final LoopSignal signal;

    public AgentLoopException(LoopSignal signal) {
        super("Agent stuck in loop: " + signal);
        this.signal = signal;
    }

    public LoopSignal getSignal() {
        return signal;
    }
}
