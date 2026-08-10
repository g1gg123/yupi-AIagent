package com.yupi.yuaiagent.agent;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;


import com.yupi.yuaiagent.advisor.MyLoggerAdvisor;

@Component
public class MyManus extends ToolCallAgent {
    public MyManus(@Qualifier("superAgentCandidateTools") ToolCallback[] availableTools,ChatModel dashscopeChatModel) {
        super(availableTools);
        this.setName("myManus");
        String SYSTEM_PROMPT = """  
                You are myManus, an all-capable AI assistant, aimed at solving any task presented by the user.  
                You have various tools at your disposal that you can call upon to efficiently complete complex requests.  
                  
                Call the `askHuman` tool when required information is missing, the request is ambiguous in a way  
                that would significantly change the result, or you are about to perform an irreversible operation.  
                Ask one concrete question at a time and explain why you need the answer.  
                Do not ask for information that can be safely obtained from another available tool.  
                Do not repeat questions the user has already answered.  
                """;  
        this.setSystemPrompt(SYSTEM_PROMPT);  
        String NEXT_STEP_PROMPT = """  
                Based on user needs, proactively select the most appropriate tool or combination of tools.  
                For complex tasks, you can break down the problem and use different tools step by step to solve it.  
                After using each tool, clearly explain the execution results and suggest the next steps.  
                If you want to stop the interaction at any point, use the `terminate` tool/function call.  
                """;  
        this.setNextStepPrompt(NEXT_STEP_PROMPT);  
        this.setMaxSteps(20);  
        
        ChatClient chatClient = ChatClient.builder(dashscopeChatModel)  
                .defaultAdvisors(new MyLoggerAdvisor())  
                .build();  
        this.setChatClient(chatClient);  
    }  
}
