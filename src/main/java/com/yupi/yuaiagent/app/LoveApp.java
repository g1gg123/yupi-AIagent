package com.yupi.yuaiagent.app;

import com.yupi.yuaiagent.advisor.IllegalWordAdvisor;
import com.yupi.yuaiagent.advisor.MyLoggerAdvisor;
import com.yupi.yuaiagent.chatmemory.FileBasedChatMemory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import static org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY;
import static org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor.CHAT_MEMORY_RETRIEVE_SIZE_KEY;

@Component  
@Slf4j
public class LoveApp {
    private final ChatClient chatClient;

    private final static String SYSTEM_PROMPT=SystemPrompt.SYSTEM_PROMPT;

    @jakarta.annotation.Resource(name = "PgVectorVectorStore")
    private VectorStore pgVectorStore;

    //prompttemplate模板
    private final Resource systemPromptResource;
    private final Resource userPromptResource;
    
    @jakarta.annotation.Resource
    private VectorStore loveAppVectorStore;

    @jakarta.annotation.Resource(name = "loveAppLocalRagAdvisor")
    private Advisor loveAppLocalRagAdvisor;

    @jakarta.annotation.Resource(name = "loveAppRagCloudAdvisor")
    private Advisor loveAppRagCloudAdvisor;


    /**
     * 初始化AI客户端
     * @param dashScopeChatModel
     */
    public LoveApp(@Qualifier("dashscopeChatModel") ChatModel dashScopeChatModel,
                   @Value("classpath:/prompts/love-system.st")Resource systemPromptResource,
                   @Value("classpath:/prompts/love-user.st")Resource userPromptResource){
        String fileDir=System.getProperty("user.dir")+"/tmp/chat-memory";
        
        this.systemPromptResource=systemPromptResource;
        this.userPromptResource=userPromptResource;

        //自定义的chatmemory
        ChatMemory chatMemory=new FileBasedChatMemory(fileDir);

        //基于内存的对话记忆
        //ChatMemory chatMemory=new InMemoryChatMemory();
        chatClient=ChatClient.builder(dashScopeChatModel)
                                .defaultSystem(SYSTEM_PROMPT)
                                .defaultAdvisors(
                                        new MessageChatMemoryAdvisor(chatMemory),
                                        //自定义的日志advisor
                                        new MyLoggerAdvisor(),
                                        //自定义的违规词检测Advisor
                                        new IllegalWordAdvisor()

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
    public String doChat(
        String message,
        String chatId,
        String userName) {

    String systemPrompt = renderTemplate(
            systemPromptResource,
            Map.of(
                    "assistantName", "恋爱大师",
                    "targetAudience", "18～35 岁的年轻人",
                    "language", "简体中文",
                    "responseStyle", "温暖、专业、真诚、非评判"
            )
    );

    String userPrompt = renderTemplate(
            userPromptResource,
            Map.of(
                    "userName",
                    userName == null || userName.isBlank()
                            ? "用户"
                            : userName,
                    "question", message
            )
    );

    ChatResponse chatResponse = chatClient
            .prompt()
            .system(systemPrompt)
            .user(userPrompt)
            .advisors(spec -> spec
                    .param(
                            CHAT_MEMORY_CONVERSATION_ID_KEY,
                            chatId
                    )
                    .param(
                            CHAT_MEMORY_RETRIEVE_SIZE_KEY,
                            10
                    ))
            .call()
            .chatResponse();

    return chatResponse
            .getResult()
            .getOutput()
            .getText();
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

    /**
     * 引入QuestionAnswerAdvisor做rag查询增强
     * @param message
     * @param chatId
     * @return
     */
    public String doChatWithRag(String message,String chatId){
        ChatResponse chatResponse=chatClient
                                .prompt()
                                .user(message)
                                .advisors(
                                        spec->spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY,chatId)
                                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY,10)
                                )
                                .advisors(new MyLoggerAdvisor())
                                //结合rag回答
                                //.advisors(new QuestionAnswerAdvisor(loveAppVectorStore))
                                //基于pgvecto向量存储回答
                                //.advisors(new QuestionAnswerAdvisor(pgVectorStore))
                                //结合云知识库回答
                                //.advisors(loveAppRagCloudAdvisor)
                                //基于 Retrieval​AugmentationAdvisor 查询增强‌顾问,基于元信息过滤
                                .advisors(loveAppLocalRagAdvisor)
                                .call()
                                .chatResponse();
        String content=chatResponse.getResult().getOutput().getText();
        log.info("content: {}",content);
        return content;
    }

    /**
     * 使用阿里云百炼知识库进行 RAG 查询增强。
     *
     * @param message 用户问题
     * @param chatId 会话 ID
     * @return 云知识库增强后的回答
     */
    public String doChatWithRagCloud(String message, String chatId) {
        ChatResponse chatResponse = chatClient
                .prompt()
                .user(message)
                .advisors(spec -> spec
                        .param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
                .advisors(new MyLoggerAdvisor())
                .advisors(loveAppRagCloudAdvisor)
                .call()
                .chatResponse();
        String content = chatResponse.getResult().getOutput().getText();
        log.info("cloud rag content: {}", content);
        return content;
    }


    /**
     * 在进入Advisor完成渲染
     * @param resource
     * @param params
     * @return
     */
    private String renderTemplate(Resource resource,Map<String,Object> params) {
        try{
                String templateText=resource.getContentAsString(StandardCharsets.UTF_8);
                 // 每次创建新的 PromptTemplate，避免并发共享可变对象
                PromptTemplate promptTemplate =new PromptTemplate(templateText);
                return promptTemplate.render(params);
        }catch(Exception e){
                log.error("Failed to render template", e);
                return "";
        }
    }

    //AI知识库调用工具
    @jakarta.annotation.Resource
    private ToolCallback[] allTools;
    public String doChatWithTools(String message,String chatId){
        ChatResponse response = chatClient
                .prompt()
                .user(message)
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
                .advisors(new MyLoggerAdvisor())
                .tools(allTools)
                .call()
                .chatResponse();
        String content = response.getResult().getOutput().getText();
        log.info("content: {}", content);
        return content;
    }

}
