package com.yupi.yuaiagent.flow;

import com.yupi.yuaiagent.flow.model.ExecutionPlan;

public interface PlanningService {

    ExecutionPlan createPlan(String userRequest);

    ExecutionPlan replan(
            String userRequest,
            ExecutionPlan currentPlan,
            String failureReason);
}