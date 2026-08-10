package com.yupi.yuaiagent.agent;

import com.yupi.yuaiagent.agent.guard.LoopSignal;
import com.yupi.yuaiagent.agent.model.AgentState;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 第八章 8.6：循环恢复预算耗尽时，
 * Agent 应抛出结构化的 AgentLoopException，
 * 由 AgentPlanStepExecutor 交给 PlanningFlow 触发重规划，
 * 而不是静默结束并把错误文本当成成功结果。
 */
class BaseAgentLoopRecoveryTest {

    /** 每一步都追加同一条助手消息，必然触发循环检测 */
    private static final class LoopingAgent extends BaseAgent {
        @Override
        public String step() {
            getMessageList().add(new AssistantMessage("重复文本"));
            return "ok";
        }
    }

    @Test
    void shouldThrowAgentLoopExceptionWhenRecoveryBudgetExhausted() {
        LoopingAgent agent = new LoopingAgent();

        AgentLoopException exception = assertThrows(
                AgentLoopException.class,
                () -> agent.run("目标"));

        // 结构化失败携带循环信号，可供工作流层判断
        assertNotNull(exception.getSignal());
        assertEquals(LoopSignal.Type.REPEATED_TEXT,
                exception.getSignal().type());
        assertTrue(exception.getMessage().contains("Agent stuck in loop"));
        // 状态必须是 ERROR，不能是 FINISHED，
        // 否则 AgentPlanStepExecutor 会把失败当成成功
        assertEquals(AgentState.ERROR, agent.getState());
    }
}
