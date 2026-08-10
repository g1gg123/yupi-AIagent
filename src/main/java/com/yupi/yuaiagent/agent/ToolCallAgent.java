package com.yupi.yuaiagent.agent;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.ToolCallback;

import com.yupi.yuaiagent.agent.model.AgentState;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;

/**
 * 共有3种方式实现
 * 
 * 1）基于 ⁠Spring AI‌ 的工具调用能力，​手动控制工具执行。
 * 
 * 其实 Spring 的 ChatClient 已经支持选择工具进行调用（内部完成了 think、act、observe），但这里我们要自主实现，可以使用
 * Spring AI 提供的 手动控制工具执行。
 * 
 * 2）基于 ⁠Spring AI‌ 的工具调用能力，​简化调用流程。
 * 
 * 由于 Spr⁠ing AI 完全托管了‌工具调用，我们可以直接把​所有工具调用的代码作为 think 方法，而 a‌ct 方法不定义任何动作。
 * 
 * 3）自主实现工具调用能力。
 * 
 * 也就是工具调用⁠章节提到的实现原理：自己写‌ Prompt，引导 AI​ 回复想要调用的工具列表和调用参数，然后再执行工具并‌将结果返送给 AI
 * 再次执行。
 * ToolCallAgent
 * 
 * 此处采用第一种方案
 */

@EqualsAndHashCode(callSuper = true)
@Data
@Slf4j
public class ToolCallAgent extends ReActAgent {
    // 可用的工具
    private final ToolCallback[] availableTools;

    // 保存工具的调用结果
    private ChatResponse toolCallChatResponse;

    // 工具调用管理者
    private final ToolCallingManager toolCallingManager;

    // 规范化模型生成的工具参数，确保执行和后续消息回放使用合法 JSON
    private final ToolCallArgumentsNormalizer toolCallArgumentsNormalizer;

    // 关闭springAI的自动工具调用
    private final ChatOptions chatOptions;

    public ToolCallAgent(ToolCallback[] availableTools) {
        super();
        this.availableTools = availableTools;
        this.toolCallingManager = ToolCallingManager.builder().build();
        this.toolCallArgumentsNormalizer = new ToolCallArgumentsNormalizer();

        this.chatOptions = ToolCallingChatOptions.builder()
                .toolCallbacks(List.of(availableTools))
                .internalToolExecutionEnabled(false)
                .build();
    }

    /**
     * 传入工具
     */
    @Override
    public boolean think(){
        //1.检验提示词
        if(StrUtil.isNotBlank(getNextStepPrompt())){
            UserMessage userMessage = new UserMessage(getNextStepPrompt());  
            getMessageList().add(userMessage);  
        }
        
        //2.调用AI大模型，获取调用的结果
        List<Message> messageList=getMessageList();
        Prompt prompt = new Prompt(messageList, chatOptions);
        try {
            ChatResponse rawChatResponse = getChatClient().prompt(prompt)
                    .system(getSystemPrompt())
                    .call()
                    .chatResponse();
            ChatResponse chatResponse = toolCallArgumentsNormalizer.normalize(rawChatResponse);

            //3.解析工具调用结果，获取要调用的工具
            this.toolCallChatResponse = chatResponse;
            AssistantMessage assistantMessage = chatResponse.getResult().getOutput();
            //输出提示信息
            String result=assistantMessage.getText();
            //获取要调用的工具列表
            List<AssistantMessage.ToolCall> toolCallList = assistantMessage.getToolCalls();
            log.info(getName() + "的思考: " + result);
            log.info(getName() + "选择了 " + toolCallList.size() + " 个工具来使用");
            String toolCallInfo = toolCallList.stream()
                    .map(toolCall -> String.format("工具名称：%s,参数：%s",
                            toolCall.name(),
                            toolCall.arguments())
                    )
                    .collect(Collectors.joining("\n"));
            log.info(toolCallInfo);
            //没有要调用的工具，表示思考完成，不再继续调用模型
            if (toolCallList.isEmpty()) {
                //记录助手消息
                getMessageList().add(assistantMessage) ;
                return false;
            } else {
                return true;
            }
        } catch (Exception e) {
            log.error(getName() + "的思考过程遇到了问题", e);
            getMessageList().add(  
                new AssistantMessage("处理时遇到错误: " + e.getMessage()));  
            return false;  
        } 
        //异常处理
    }
 
    /**
     * 执行工具调用并处理结果
     */
    @Override
    public String act() {
        ChatResponse chatResponse = toolCallChatResponse;
        if (chatResponse == null) {
            return "没有工具调用结果";
        }
        //获取AI返回的工具调用
        Prompt prompt = new Prompt(getMessageList(), chatOptions); 
        //调用工具 
        ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(prompt, toolCallChatResponse);  
        //记录消息上下文
        setMessageList(toolExecutionResult.conversationHistory());  
        //获取工具响应
        ToolResponseMessage toolResponseMessage = (ToolResponseMessage) CollUtil.getLast(toolExecutionResult.conversationHistory());  
        String results = toolResponseMessage.getResponses().stream()  
                .map(response -> "工具 " + response.name() + " 完成了它的任务！结果: " + response.responseData())  
                .collect(Collectors.joining("\n"));  

        boolean terminateToolCalled = toolResponseMessage.getResponses().stream()  
                .anyMatch(response -> "doTerminate".equals(response.name()));  
        if (terminateToolCalled) {  
            setState(AgentState.FINISHED);  
        }  
        log.info(results);  
        return results;
    }
}
