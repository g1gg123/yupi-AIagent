 package com.yupi.yuaiagent.config;

 import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
 import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
 import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
 import org.springframework.ai.chat.client.ChatClient;
 import org.springframework.beans.factory.annotation.Value;
 import org.springframework.context.annotation.Bean;
 import org.springframework.context.annotation.Configuration;

 @Configuration
 public class VisionChatModelConfig {

     @Bean
     public ChatClient visionChatClient(@Value("${spring.ai.dashscope.api-key}") String apiKey) {
         DashScopeApi dashScopeApi = DashScopeApi.builder()
                 .apiKey(apiKey)
                 .build();

         DashScopeChatOptions options = DashScopeChatOptions.builder()
                 .withModel("qwen-vl-plus")
                 .withMultiModel(true)
                 .build();

         DashScopeChatModel chatModel = DashScopeChatModel.builder()
                 .dashScopeApi(dashScopeApi)
                 .defaultOptions(options)
                 .build();

         return ChatClient.builder(chatModel).build();
     }
 }
