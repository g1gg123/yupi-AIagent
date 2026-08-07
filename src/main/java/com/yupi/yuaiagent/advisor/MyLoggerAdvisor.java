package com.yupi.yuaiagent.advisor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientMessageAggregator;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import reactor.core.publisher.Flux;

@Slf4j
public class MyLoggerAdvisor implements CallAdvisor, StreamAdvisor {

    @Override
    public String getName(){
        return this.getClass().getSimpleName();
    }

    @Override
    public int getOrder(){
        return 0;
    }

    private ChatClientRequest before(ChatClientRequest request) {
        log.info("AI request: {}", request.prompt().getUserMessage().getText());
        return request;
    }

    private void observeAfter(ChatClientResponse response) {
        if (response.chatResponse() != null && response.chatResponse().getResult() != null) {
            log.info("AI response: {}", response.chatResponse().getResult().getOutput().getText());
        }
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        ChatClientRequest updatedRequest = before(request);
        ChatClientResponse response = chain.nextCall(updatedRequest);
        observeAfter(response);
        return response;
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        ChatClientRequest updatedRequest = before(request);
        Flux<ChatClientResponse> responses = chain.nextStream(updatedRequest);
        return new ChatClientMessageAggregator()
                .aggregateChatClientResponse(responses, this::observeAfter);
    }
}
