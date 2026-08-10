package com.yupi.yuaiagent.controller;

import java.io.IOException;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.yupi.yuaiagent.agent.MyManus;
import com.yupi.yuaiagent.app.LoveApp;
import com.yupi.yuaiagent.flow.PlanningFlow;
import com.yupi.yuaiagent.flow.PlanningFlowResult;

import jakarta.annotation.Resource;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/ai")
public class AiController {
    @Resource
    private LoveApp loveApp;

    @Resource
    private ToolCallback[] allTools;

    @Resource
    private ChatModel dashscopeChatModel;

    @Resource
    private PlanningFlow planningFlow;

    /**
     * 简单的AI聊天（同步）
     * @param message 聊天内容
     * @param chatId 聊天id
     * @return 聊天结果
     */
    @GetMapping("love_app/chat/sync")
    public String doChatWithLoveAppSync(String message,String chatId){
        return loveApp.doChat(message, chatId,"");
    }

    /**
     * 流式传输1 返回Flux响应对象
     * @param message
     * @param chatId
     * @return
     */
    @GetMapping(value = "/love_app/chat/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> doChatWithLoveAppSSE(String message, String chatId) {
        return loveApp.doChatByStream(message, chatId);
    }
    /**
     * 流式传输2 返回flux对象
     * @param message
     * @param chatId
     * @return
     */
    @GetMapping(value = "/love_app/chat/serverSentEvent")
    public Flux<ServerSentEvent<String>> doChatWithLoveAppServerSentEvent(String message, String chatId) {
        return loveApp.doChatByStream(message, chatId)
                .map(chunk -> ServerSentEvent.<String>builder()
                        .data(chunk)
                        .build());
    }
    /**
     * 流式传输3 通过 send 方法​持续向 SseEmitter 发送消息（‌有点像 IO 操作）
     * @param message
     * @param chatId
     * @return
     */
    @GetMapping("/love_app/chat/sse/emitter")
    public SseEmitter doChatWithLoveAppSseEmitter(String message, String chatId) {
        SseEmitter emitter = new SseEmitter(180000L); 
        //获取flux响应对象流
        loveApp.doChatByStream(message, chatId)
                .subscribe(             
                        chunk -> {
                            try {
                                emitter.send(chunk);
                            } catch (IOException e) {
                                emitter.completeWithError(e);
                            }
                        },
                        emitter::completeWithError,
                        emitter::complete
                );
        
        return emitter;
    }

    @GetMapping("/manus/chat")
    public SseEmitter doChatWithManus(String message) {
        MyManus myManus = new MyManus(allTools, dashscopeChatModel);
        return myManus.runStream(message);
    }

    /**
     * 超级智能体（第八章：规划并执行工作流）
     * Planner 生成结构化计划，PlanningFlow 逐步委派领域 Agent 执行，
     * 失败自动重试 / 重规划，最终返回完整计划与汇总结果。
     * @param message 用户目标
     * @return 工作流执行结果（成功标志、计划快照、汇总输出或失败原因）
     */
    @GetMapping("/super_agent/chat")
    public PlanningFlowResult doChatWithSuperAgent(String message) {
        return planningFlow.run(message);
    }
}
