package com.yupi.yuaiagent.agent;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

import com.yupi.yuaiagent.agent.model.AgentState;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;


/**
 * 抽象基础代理类
 * 
 * 提供状态转换、内存管理和基于步骤执行循环的基功能
 * BaseAgent
 */
@Data
@Slf4j
public abstract class BaseAgent {
    // 核心属性
    private String name;

    //提示词
    private String systemPrompt;
    private String nextStepPrompt;

    //代理状态
    private AgentState state=AgentState.IDLE;

    //步数
    private int maxSteps=10;
    private int currentStep=0;
    
    //llm大模型
    private ChatClient chatClient;

    //Memory记忆
    private List<Message> messageList=new ArrayList<>();

    /**
     * 运行代理
     * @param userPrompt
     * @return
     */
    public String run(String userPrompt){
        if(this.state!=AgentState.IDLE){
            throw new RuntimeException("Cannot run agent from state: "+this.state);
        }
        if (userPrompt.isBlank()) {  
            throw new RuntimeException("Cannot run agent with empty user prompt");  
        }  
        
        state = AgentState.RUNNING;  
        //记录消息上下文
        messageList.add(new UserMessage(userPrompt));
        //结果列表
        List<String> results=new ArrayList<>();
        //执行循环
        try {  
            for (int i = 0; i < maxSteps && state != AgentState.FINISHED; i++) {  
                int stepNumber = i + 1;  
                currentStep = stepNumber;  
                log.info("Executing step " + stepNumber + "/" + maxSteps);  
                //单步执行的结果
                String stepResult = step();  
                String result = "Step " + stepNumber + ": " + stepResult;  
                results.add(result);  
            }  
            
            if (currentStep >= maxSteps) {  
                state = AgentState.FINISHED;  
                results.add("Terminated: Reached max steps (" + maxSteps + ")");  
            }  
            return String.join("\n", results);  
        } catch (Exception e) {  
            state = AgentState.ERROR;  
            log.error("Error executing agent", e);  
            return "执行错误" + e.getMessage();  
        } finally {  
            
            this.cleanup();  
        }  
    }

    //定义单个方法
    public abstract String step();

    //清理资源
    protected void cleanup(){};
}
