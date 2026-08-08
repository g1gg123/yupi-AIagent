package com.yupi.yuaiagent.interaction;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Web 场景下的人机交互实现。
 * <p>
 * 创建待回答问题后，通过 SSE 向前端发送 {@code HUMAN_INPUT_REQUIRED} 事件，
 * 然后挂起等待用户通过 {@code /questions/{id}/answer} 接口回答。
 */
public final class WebHumanInputProvider implements HumanInputProvider {

    private final PendingQuestionStore store;
    private final Duration timeout;

    public WebHumanInputProvider(PendingQuestionStore store, Duration timeout) {
        this.store = store;
        this.timeout = timeout;
    }

    @Override
    public String ask(String question) {
        PendingQuestionStore.PendingQuestion pending = store.create(question);

        SseEmitter emitter = HumanInputContext.getEmitter();
        if (emitter != null) {
            sendEvent(emitter, pending);
        }

        return store.await(pending, timeout);
    }

    private void sendEvent(SseEmitter emitter, PendingQuestionStore.PendingQuestion pending) {
        try {
            emitter.send(SseEmitter.event()
                    .name("HUMAN_INPUT_REQUIRED")
                    .data(Map.of(
                            "questionId", pending.id(),
                            "question", pending.question(),
                            "timeoutSeconds", timeout.toSeconds())));
        } catch (IOException exception) {
            throw new HumanInputException("发送人机交互事件失败", exception);
        }
    }
}
