package com.yupi.yuaiagent.flow;

import java.util.Optional;
import java.util.stream.Collectors;

import com.yupi.yuaiagent.flow.model.ExecutionPlan;
import com.yupi.yuaiagent.flow.model.PlanStep;
import com.yupi.yuaiagent.flow.model.PlanStepStatus;

/**
 * “规划并执行”工作流
 * 负责驱动计划状态机：选择下一个未完成步骤、委派执行、
 * 失败重试、重试耗尽后重新规划，直到全部完成或预算耗尽。
 */
public final class PlanningFlow {

    private final PlanningService planningService;
    private final PlanStepExecutor stepExecutor;
    private final int maxTotalExecutions;
    private final int maxRetriesPerStep;
    private final int maxReplans;

    public PlanningFlow(
            PlanningService planningService,
            PlanStepExecutor stepExecutor,
            int maxTotalExecutions,
            int maxRetriesPerStep,
            int maxReplans) {
        this.planningService = planningService;
        this.stepExecutor = stepExecutor;
        this.maxTotalExecutions = maxTotalExecutions;
        this.maxRetriesPerStep = maxRetriesPerStep;
        this.maxReplans = maxReplans;
    }

    public PlanningFlowResult run(String userRequest) {
        if (userRequest == null || userRequest.isBlank()) {
            throw new IllegalArgumentException(
                    "userRequest must not be blank");
        }

        ExecutionPlan plan = planningService.createPlan(userRequest);
        int totalExecutions = 0;
        int replans = 0;

        while (totalExecutions < maxTotalExecutions) {
            Optional<PlanStep> nextStep = findNextStep(plan);

            if (nextStep.isEmpty()) {
                boolean allCompleted = plan.getSteps().stream()
                        .allMatch(step -> step.getStatus()
                                == PlanStepStatus.COMPLETED);
                if (allCompleted) {
                    return PlanningFlowResult.completed(
                            plan, buildCompletedContext(plan));
                }
                return PlanningFlowResult.failed(
                        plan, "没有可执行步骤，但计划尚未全部完成");
            }

            PlanStep step = nextStep.get();
            step.setStatus(PlanStepStatus.IN_PROGRESS);
            totalExecutions++;

            try {
                String result = stepExecutor.execute(
                        step, buildCompletedContext(plan));
                step.setResult(result);
                step.setLastError(null);
                step.setStatus(PlanStepStatus.COMPLETED);
            } catch (Exception exception) {
                step.setRetryCount(step.getRetryCount() + 1);
                step.setLastError(exception.getMessage());

                if (step.getRetryCount() <= maxRetriesPerStep) {
                    step.setStatus(PlanStepStatus.NOT_STARTED);
                    continue;
                }

                step.setStatus(PlanStepStatus.BLOCKED);
                if (replans >= maxReplans) {
                    return PlanningFlowResult.failed(
                            plan,
                            "步骤失败且重规划预算已耗尽："
                                    + exception.getMessage());
                }

                replans++;
                plan = planningService.replan(
                        userRequest, plan, exception.getMessage());
            }
        }

        return PlanningFlowResult.failed(
                plan,
                "达到最大执行次数 " + maxTotalExecutions);
    }

    private Optional<PlanStep> findNextStep(ExecutionPlan plan) {
        return plan.getSteps().stream()
                .filter(step -> step.getStatus()
                        == PlanStepStatus.NOT_STARTED)
                .findFirst();
    }

    private String buildCompletedContext(ExecutionPlan plan) {
        return plan.getSteps().stream()
                .filter(step -> step.getStatus()
                        == PlanStepStatus.COMPLETED)
                .map(step -> step.getId() + ": " + step.getResult())
                .collect(Collectors.joining("\n"));
    }
}
