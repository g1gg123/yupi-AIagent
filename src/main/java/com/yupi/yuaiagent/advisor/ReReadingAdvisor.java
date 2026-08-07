package com.yupi.yuaiagent.advisor;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;


public class ReReadingAdvisor implements BaseAdvisor {

    /**
     * 执行请求前，改写prompt
     * @param request 当前 ChatClient 请求
     * @param chain Advisor 调用链
     * @return 改写后的请求
     */
    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
        String inputQuery = request.prompt().getUserMessage().getText();
        String rewrittenQuery = "%s%nRead the question again: %s".formatted(inputQuery, inputQuery);
        return request.mutate()
                .prompt(request.prompt().augmentUserMessage(rewrittenQuery))
                .build();
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        return response;
    }

    @Override
    public int getOrder() {
        return 0;
    }

    @Override
    public String getName() {
        return this.getClass().getSimpleName();
    }
}
