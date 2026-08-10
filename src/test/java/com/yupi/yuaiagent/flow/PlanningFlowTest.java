package com.yupi.yuaiagent.flow;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.yupi.yuaiagent.flow.model.ExecutionPlan;
import com.yupi.yuaiagent.flow.model.PlanStep;
import com.yupi.yuaiagent.flow.model.PlanStepStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanningFlowTest {

    @Test
    void shouldCompleteAllSteps() {
        ExecutionPlan plan = planWithTwoSteps();

        PlanningService planner = new PlanningService() {
            @Override
            public ExecutionPlan createPlan(String request) {
                return plan;
            }

            @Override
            public ExecutionPlan replan(
                    String request,
                    ExecutionPlan current,
                    String reason) {
                throw new AssertionError("不应该重规划");
            }
        };

        PlanStepExecutor executor = (step, context) ->
                "完成：" + step.getDescription();

        PlanningFlow flow = new PlanningFlow(
                planner, executor, 10, 1, 1);

        PlanningFlowResult result = flow.run("制定约会计划");

        assertTrue(result.success());
        assertNull(result.error());
        assertTrue(result.plan().getSteps().stream()
                .allMatch(step -> step.getStatus()
                        == PlanStepStatus.COMPLETED));
    }

    @Test
    void shouldRetryStepOnceAndSucceedOnSecondAttempt() {
        ExecutionPlan plan = planWithTwoSteps();
        AtomicInteger stepTwoAttempts = new AtomicInteger();

        PlanningService planner = fixedPlanner(plan);
        PlanStepExecutor executor = (step, context) -> {
            if ("step-2".equals(step.getId())
                    && stepTwoAttempts.incrementAndGet() == 1) {
                throw new PlanningException("模拟第一次失败");
            }
            return "完成：" + step.getDescription();
        };

        PlanningFlow flow = new PlanningFlow(
                planner, executor, 10, 1, 0);

        PlanningFlowResult result = flow.run("制定约会计划");

        assertTrue(result.success());
        assertEquals(2, stepTwoAttempts.get());
        PlanStep stepTwo = plan.getSteps().get(1);
        assertEquals(PlanStepStatus.COMPLETED, stepTwo.getStatus());
        assertEquals(1, stepTwo.getRetryCount());
        assertNull(stepTwo.getLastError());
    }

    @Test
    void shouldReplanWhenStepRetriesExhausted() {
        ExecutionPlan plan = planWithTwoSteps();
        Map<String, Integer> executionsPerStep = new HashMap<>();
        List<String> replanReasons = new ArrayList<>();

        PlanningService planner = new PlanningService() {
            @Override
            public ExecutionPlan createPlan(String request) {
                return plan;
            }

            @Override
            public ExecutionPlan replan(
                    String request,
                    ExecutionPlan current,
                    String reason) {
                replanReasons.add(reason);
                // 新计划保留已完成的 step-1，用新的 step-3 替代被阻塞的 step-2
                PlanStep completedStepOne = current.getSteps().get(0);
                assertEquals(PlanStepStatus.COMPLETED,
                        completedStepOne.getStatus());
                assertEquals("完成：选择约会地点",
                        completedStepOne.getResult());

                ExecutionPlan newPlan = new ExecutionPlan();
                newPlan.setGoal(current.getGoal());
                newPlan.setVersion(current.getVersion() + 1);
                newPlan.setReplanCount(current.getReplanCount() + 1);
                newPlan.setSteps(new ArrayList<>(List.of(
                        completedStepOne,
                        step("step-3", "改选室内约会方案"))));
                return newPlan;
            }
        };

        PlanStepExecutor executor = (step, context) -> {
            executionsPerStep.merge(step.getId(), 1, Integer::sum);
            if ("step-2".equals(step.getId())) {
                throw new PlanningException("餐厅订位失败");
            }
            return "完成：" + step.getDescription();
        };

        PlanningFlow flow = new PlanningFlow(
                planner, executor, 10, 1, 1);

        PlanningFlowResult result = flow.run("制定约会计划");

        assertTrue(result.success());
        // step-2 初次执行 + 一次重试，然后被阻塞并触发重规划
        assertEquals(2, executionsPerStep.get("step-2"));
        assertEquals(1, replanReasons.size());
        assertTrue(replanReasons.get(0).contains("餐厅订位失败"));
        // 重规划不会再次执行已经完成的副作用步骤
        assertEquals(1, executionsPerStep.get("step-1"));
        assertEquals(1, executionsPerStep.get("step-3"));
        assertEquals(PlanStepStatus.BLOCKED,
                plan.getSteps().get(1).getStatus());
    }

    @Test
    void shouldFailWhenReplanBudgetExhausted() {
        ExecutionPlan plan = planWithTwoSteps();

        PlanningService planner = new PlanningService() {
            @Override
            public ExecutionPlan createPlan(String request) {
                return plan;
            }

            @Override
            public ExecutionPlan replan(
                    String request,
                    ExecutionPlan current,
                    String reason) {
                throw new AssertionError("重规划预算为 0，不应该重规划");
            }
        };

        PlanStepExecutor executor = (step, context) -> {
            if ("step-2".equals(step.getId())) {
                throw new PlanningException("餐厅订位失败");
            }
            return "完成：" + step.getDescription();
        };

        PlanningFlow flow = new PlanningFlow(
                planner, executor, 10, 1, 0);

        PlanningFlowResult result = flow.run("制定约会计划");

        assertFalse(result.success());
        assertTrue(result.error().contains("重规划预算已耗尽"));
        assertEquals(PlanStepStatus.BLOCKED,
                plan.getSteps().get(1).getStatus());
    }

    @Test
    void shouldFailWhenTotalExecutionsReached() {
        ExecutionPlan plan = planWithTwoSteps();

        PlanningService planner = fixedPlanner(plan);
        // 执行器始终失败且重试预算充足，
        // 步骤不断回到 NOT_STARTED，最终耗尽总执行次数
        PlanStepExecutor executor = (step, context) -> {
            throw new PlanningException("持续失败");
        };

        PlanningFlow flow = new PlanningFlow(
                planner, executor, 3, 100, 0);

        PlanningFlowResult result = flow.run("制定约会计划");

        assertFalse(result.success());
        assertTrue(result.error().contains("达到最大执行次数 3"));
    }

    @Test
    void shouldPropagatePlannerValidationFailure() {
        PlanningService planner = new PlanningService() {
            @Override
            public ExecutionPlan createPlan(String request) {
                // 对应 LlmPlanningService 校验失败：
                // 空计划、重复 id 或未知 Agent
                throw new PlanningException("计划至少需要一个步骤");
            }

            @Override
            public ExecutionPlan replan(
                    String request,
                    ExecutionPlan current,
                    String reason) {
                throw new AssertionError("不应该重规划");
            }
        };

        PlanStepExecutor executor = (step, context) -> {
            throw new AssertionError("不应该执行任何步骤");
        };

        PlanningFlow flow = new PlanningFlow(
                planner, executor, 10, 1, 1);

        PlanningException exception = assertThrows(
                PlanningException.class,
                () -> flow.run("制定约会计划"));
        assertTrue(exception.getMessage().contains("至少需要一个步骤"));
    }

    @Test
    void shouldPassCompletedResultsToLaterSteps() {
        ExecutionPlan plan = planWithTwoSteps();
        List<String> contextsSeenByStepTwo = new ArrayList<>();

        PlanningService planner = fixedPlanner(plan);
        PlanStepExecutor executor = (step, context) -> {
            if ("step-2".equals(step.getId())) {
                contextsSeenByStepTwo.add(context);
            }
            return "完成：" + step.getDescription();
        };

        PlanningFlow flow = new PlanningFlow(
                planner, executor, 10, 1, 1);

        PlanningFlowResult result = flow.run("制定约会计划");

        assertTrue(result.success());
        assertEquals(1, contextsSeenByStepTwo.size());
        assertTrue(contextsSeenByStepTwo.get(0)
                .contains("step-1: 完成：选择约会地点"));
        // 汇总输出包含所有已完成步骤的结果
        assertTrue(result.output().contains("step-1: 完成：选择约会地点"));
        assertTrue(result.output().contains("step-2: 完成：预订餐厅"));
    }

    @Test
    void shouldRejectBlankUserRequest() {
        PlanningService planner = fixedPlanner(planWithTwoSteps());
        PlanStepExecutor executor = (step, context) -> "不需要";

        PlanningFlow flow = new PlanningFlow(
                planner, executor, 10, 1, 1);

        assertThrows(IllegalArgumentException.class,
                () -> flow.run("  "));
    }

    private static PlanningService fixedPlanner(ExecutionPlan plan) {
        return new PlanningService() {
            @Override
            public ExecutionPlan createPlan(String request) {
                return plan;
            }

            @Override
            public ExecutionPlan replan(
                    String request,
                    ExecutionPlan current,
                    String reason) {
                throw new AssertionError("不应该重规划");
            }
        };
    }

    private static ExecutionPlan planWithTwoSteps() {
        ExecutionPlan plan = new ExecutionPlan();
        plan.setGoal("制定约会计划");
        plan.setSteps(new ArrayList<>(List.of(
                step("step-1", "选择约会地点"),
                step("step-2", "预订餐厅"))));
        return plan;
    }

    private static PlanStep step(String id, String description) {
        PlanStep step = new PlanStep();
        step.setId(id);
        step.setDescription(description);
        step.setAgentName("lovePlanningAgent");
        step.setStatus(PlanStepStatus.NOT_STARTED);
        return step;
    }
}
