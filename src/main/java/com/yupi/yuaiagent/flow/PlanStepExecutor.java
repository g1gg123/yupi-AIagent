package com.yupi.yuaiagent.flow;

import com.yupi.yuaiagent.flow.model.PlanStep;

/**
 * 定义步骤执行器
 * PlanStepExecutor
 */
public interface PlanStepExecutor {

    String execute(PlanStep step, String completedContext);
}