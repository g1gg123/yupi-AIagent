package com.yupi.yuaiagent.interaction;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 人机交互上下文。
 * <p>
 * 用于在同一次 Agent 执行线程中传递 SSE Emitter，使 WebHumanInputProvider 能够向前端
 * 发送 {@code HUMAN_INPUT_REQUIRED} 事件。
 */
public final class HumanInputContext {

    private static final ThreadLocal<SseEmitter> CURRENT_EMITTER = new ThreadLocal<>();

    public static void setEmitter(SseEmitter emitter) {
        CURRENT_EMITTER.set(emitter);
    }

    public static SseEmitter getEmitter() {
        return CURRENT_EMITTER.get();
    }

    public static void clear() {
        CURRENT_EMITTER.remove();
    }
}
