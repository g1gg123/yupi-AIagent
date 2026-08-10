package com.yupi.yuaiagent.interaction;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Web 场景下的人机交互等待仓库。
 * <p>
 * Agent 线程创建问题后挂起等待；用户通过 {@code /questions/{id}/answer} 接口回答后，
 * 对应的 {@link CompletableFuture} 完成，Agent 线程恢复执行。
 */
public final class PendingQuestionStore {

    private final Map<String, PendingQuestion> pending = new ConcurrentHashMap<>();

    /**
     * 创建一个新的待回答问题。
     *
     * @param question 向用户展示的问题文本
     * @return 包含问题 ID 和等待 Future 的待回答问题
     */
    public PendingQuestion create(String question) {
        String questionId = UUID.randomUUID().toString();
        CompletableFuture<String> future = new CompletableFuture<>();
        PendingQuestion pendingQuestion = new PendingQuestion(questionId, question, future);
        pending.put(questionId, pendingQuestion);
        return pendingQuestion;
    }

    /**
     * 回答指定的问题。
     *
     * @param questionId 问题 ID
     * @param answer     用户回答
     * @return 是否成功完成等待中的问题
     */
    public boolean answer(String questionId, String answer) {
        PendingQuestion question = pending.remove(questionId);
        return question != null && question.future().complete(answer);
    }

    /**
     * 等待用户回答，直到超时。
     *
     * @param question 待回答问题
     * @param timeout  超时时间
     * @return 用户回答
     * @throws HumanInputException 等待被中断、超时或失败
     */
    public String await(PendingQuestion question, Duration timeout) {
        try {
            return question.future().get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            pending.remove(question.id());
            throw new HumanInputException("等待用户回答被中断", exception);
        } catch (Exception exception) {
            pending.remove(question.id());
            throw new HumanInputException("等待用户回答超时或失败", exception);
        }
    }

    /**
     * 查询当前待回答的问题（若有）。
     * <p>
     * 单用户工作流同一时刻至多一个待回答问题（Agent 提问后会挂起等待回答），
     * 供一次性同步接口的前端轮询使用。
     *
     * @return 当前待回答问题，无则空
     */
    public Optional<PendingQuestion> current() {
        return pending.values().stream().findFirst();
    }

    /**
     * 待回答问题记录。
     */
    public record PendingQuestion(
            String id,
            String question,
            CompletableFuture<String> future) {
    }
}
