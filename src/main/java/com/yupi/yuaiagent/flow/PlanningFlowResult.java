package com.yupi.yuaiagent.flow;

import com.yupi.yuaiagent.flow.model.ExecutionPlan;

/**
 * PlanningFlow 的最终执行结果（不可变）
 */
public record PlanningFlowResult(
        boolean success,
        ExecutionPlan plan,
        String output,
        String error) {

    public static PlanningFlowResult completed(
            ExecutionPlan plan,
            String output) {
        return new PlanningFlowResult(
                true, plan, output, null);
    }

    public static PlanningFlowResult failed(
            ExecutionPlan plan,
            String error) {
        return new PlanningFlowResult(
                false, plan, null, error);
    }
}
