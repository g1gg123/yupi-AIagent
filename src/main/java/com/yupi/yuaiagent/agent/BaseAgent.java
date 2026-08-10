package com.yupi.yuaiagent.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.yupi.yuaiagent.agent.guard.LoopGuard;
import com.yupi.yuaiagent.agent.guard.LoopSignal;
import com.yupi.yuaiagent.agent.model.AgentState;
import com.yupi.yuaiagent.interaction.HumanInputContext;
import cn.hutool.core.util.StrUtil;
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

    //循环检测参数
    private final LoopGuard loopGuard=new LoopGuard(2,12);
    private int loopRecoveryCount=0;
    private int maxLoopRecoveries=3;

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
                checkAndHandleLoop();
                String result = "Step " + stepNumber + ": " + stepResult;  
                results.add(result);  
            }  
            
            if (currentStep >= maxSteps) {  
                state = AgentState.FINISHED;  
                results.add("Terminated: Reached max steps (" + maxSteps + ")");  
            }  
            return String.join("\n", results);  
        } catch (AgentLoopException e) {
            state = AgentState.ERROR;
            log.error("Agent looped without recovery", e);
            throw e;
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

    /**
     * 智能体的流式输出
     * @param userPrompt
     * @return
     */
    public SseEmitter runStream(String userPrompt) {

        SseEmitter emitter = new SseEmitter(300000L);


        CompletableFuture.runAsync(() -> {
            HumanInputContext.setEmitter(emitter);
            try {
                if (this.state != AgentState.IDLE) {
                    emitter.send("错误：无法从状态运行代理: " + this.state);
                    emitter.complete();
                    return;
                }
                if (StrUtil.isBlank(userPrompt)) {
                    emitter.send("错误：不能使用空提示词运行代理");
                    emitter.complete();
                    return;
                }


                state = AgentState.RUNNING;

                messageList.add(new UserMessage(userPrompt));

                try {
                    for (int i = 0; i < maxSteps && state != AgentState.FINISHED; i++) {
                        int stepNumber = i + 1;
                        currentStep = stepNumber;
                        log.info("Executing step " + stepNumber + "/" + maxSteps);


                        String stepResult = step();
                        checkAndHandleLoop();
                        String result = "Step " + stepNumber + ": " + stepResult;


                        emitter.send(result);
                    }

                    if (currentStep >= maxSteps) {
                        state = AgentState.FINISHED;
                        emitter.send("执行结束: 达到最大步骤 (" + maxSteps + ")");
                    }

                    emitter.complete();
                } catch (Exception e) {
                    state = AgentState.ERROR;
                    log.error("执行智能体失败", e);
                    try {
                        emitter.send("执行错误: " + e.getMessage());
                        emitter.complete();
                    } catch (Exception ex) {
                        emitter.completeWithError(ex);
                    }
                } finally {

                    this.cleanup();
                }
            } catch (Exception e) {
                emitter.completeWithError(e);
            } finally {
                HumanInputContext.clear();
            }
        });


        emitter.onTimeout(() -> {
            this.state = AgentState.ERROR;
            this.cleanup();
            log.warn("SSE connection timed out");
        });

        emitter.onCompletion(() -> {
            if (this.state == AgentState.RUNNING) {
                this.state = AgentState.FINISHED;
            }
            this.cleanup();
            log.info("SSE connection completed");
        });

        return emitter;
    }

    protected void checkAndHandleLoop(){
        loopGuard.detect(getMessageList()).ifPresent(this::recoverFromLoop);
    }

    protected void recoverFromLoop(LoopSignal signal){
        loopRecoveryCount++;
        if (loopRecoveryCount == 1) {
            prependNextStepPrompt("""
                    检测到重复行为。停止沿用上一条路径。
                    请列出已经掌握的新信息、上一策略失败的原因，
                    然后选择一种实质不同的工具或推理方法。
                    """);
            return;
        }

        if (loopRecoveryCount == 2) {
            prependNextStepPrompt("""
                    第二次检测到重复行为。请放弃当前子目标，
                    回到用户最终目标重新制定剩余步骤；
                    不得再次执行相同的工具名称和参数组合。
                    """);
            return;
        }

        if (loopRecoveryCount >= maxLoopRecoveries) {
            setState(AgentState.ERROR);
            log.warn("Agent loop recovery budget exhausted after {} attempts. Last signal: {}",
                    loopRecoveryCount, signal);
            throw new AgentLoopException(signal);
        }
    }

    private void prependNextStepPrompt(String prompt) {
        String oldPrompt = getNextStepPrompt();
        setNextStepPrompt(prompt.strip() + "\n"
                + (oldPrompt == null ? "" : oldPrompt));
    }
}
