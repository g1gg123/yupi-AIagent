package com.yupi.yuaiagent.app;

import com.yupi.yuaiagent.advisor.MyLoggerAdvisor;
import com.yupi.yuaiagent.advisor.ReReadingAdvisor;
import com.yupi.yuaiagent.chatmemory.FileBasedChatMemory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

import java.util.List;

import static org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY;
import static org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor.CHAT_MEMORY_RETRIEVE_SIZE_KEY;

@Component  
@Slf4j
public class LoveApp {
    private final ChatClient chatClient;

    private final static String SYSTEM_PROMPT=SystemPrompt.SYSTEM_PROMPT;

    /**
     * 初始化AI客户端
     * @param dashScopeChatModel
     */
    public LoveApp(@Qualifier("dashscopeChatModel") ChatModel dashScopeChatModel){
        String fileDir=System.getProperty("user.dir")+"/tmp/chat-memory";

        //自定义的chatmemory
        ChatMemory chatMemory=new FileBasedChatMemory(fileDir);

        //基于内存的对话记忆
        //ChatMemory chatMemory=new InMemoryChatMemory();
        chatClient=ChatClient.builder(dashScopeChatModel)
                                .defaultSystem(SYSTEM_PROMPT)
                                .defaultAdvisors(
                                        new MessageChatMemoryAdvisor(chatMemory),
                                        //自定义的日志advisor
                                        new MyLoggerAdvisor()

                                        //自定义的RE2 Advisor
                                        //new ReReadingAdvisor()
                                )
                                .build();
    }

    /**
     * AI 基础对话
     * @param message
     * @param chatId
     * @return
     */
    public String doChat(String message,String chatId){
        ChatResponse chatResponse = chatClient
                .prompt()
                .user(message)
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
                .call()
                .chatResponse();
        String content=chatResponse.getResult().getOutput().getText();
        log.info("content: {}",content);
        return content;
    }
    //利用record快速定义类变量
    record LoveReport(String title, List<String> suggestions) {
    }


    /**
     * AI恋爱报告功能，演示结构化输出
     * @param message
     * @param chatId
     * @return
     */
    public LoveReport doChatWithReport(String message,String chatId){
        LoveReport loveReport = chatClient
                .prompt()
                .system(SYSTEM_PROMPT+"每次对话后生成恋爱结果，标题为{用户名}的恋爱报告，内容为建议列表")
                .user(message)
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
                .call()
                .entity(LoveReport.class);
        log.info("loveReport: {}",loveReport);
        return loveReport;
    }
}
