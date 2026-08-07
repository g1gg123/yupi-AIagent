package com.yupi.yuaiagent.advisor;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.core.Ordered;
import reactor.core.publisher.Flux;

import java.util.List;

public class IllegalWordAdvisor
        implements CallAdvisor, StreamAdvisor {

    private static final String REJECT_MESSAGE =
            "您的输入包含违规内容，请修改后重试。";

    /**
     * true 表示检测到违禁词
     */
    private boolean detect(String prompt) {
        return prompt != null && prompt.contains("违法信息");
    }

    /**
     * 构造固定的拒绝响应
     */
    private ChatClientResponse buildRejectedResponse(ChatClientRequest request) {

        AssistantMessage assistantMessage =
                new AssistantMessage(REJECT_MESSAGE);

        Generation generation = new Generation(assistantMessage);

        ChatResponse chatResponse =
                new ChatResponse(List.of(generation));

        return ChatClientResponse.builder()
                .chatResponse(chatResponse)
                .context(request.context())
                .build();
    }

    /**
     * 普通同步调用
     */
    @Override
    public ChatClientResponse adviseCall(
            ChatClientRequest request,
            CallAdvisorChain chain) {

        if (detect(request.prompt().getUserMessage().getText())) {
            // 不执行 chain.nextCall，因此不会调用大模型
            return buildRejectedResponse(request);
        }

        return chain.nextCall(request);
    }

    /**
     * 流式调用
     */
    @Override
    public Flux<ChatClientResponse> adviseStream(
            ChatClientRequest request,
            StreamAdvisorChain chain) {

        if (detect(request.prompt().getUserMessage().getText())) {
            // 返回一个固定的流式响应，不调用大模型
            return Flux.just(buildRejectedResponse(request));
        }

        return chain.nextStream(request);
    }

    @Override
    public String getName() {
        return getClass().getSimpleName();
    }

    /**
     * 尽量在对话记忆、Prompt 改写等 Advisor 之前执行
     */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 20;
    }
}
