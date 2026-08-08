package com.yupi.yuaiagent.agent.guard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;




/**
 * 循环检测器
 * LoopGuard
 */
public class LoopGuard {
    private final int duplicateThreshold;
    private final int assistantWindow;

    /**
     * @param duplicateThreshold 最后一条之外，允许出现多少次相同指纹
     * @param assistantWindow    最多检查最近多少条助手消息
     */
    public LoopGuard(int duplicateThreshold, int assistantWindow) {
        if (duplicateThreshold < 1) {
            throw new IllegalArgumentException("duplicateThreshold must be >= 1");
        }
        if (assistantWindow < duplicateThreshold + 1) {
            throw new IllegalArgumentException(
                    "assistantWindow must be greater than duplicateThreshold");
        }
        this.duplicateThreshold = duplicateThreshold;
        this.assistantWindow = assistantWindow;
    }

    public Optional<LoopSignal> detect(List<Message> messages){
        List<AssistantMessage> assistants=new ArrayList<>();
        for(Message message:messages){
            if(message instanceof AssistantMessage assistantMessage){
                assistants.add(assistantMessage);
            }
        }

        if(assistants.size()<duplicateThreshold+1){
            return Optional.empty();
        }

        int fromIndex=Math.max(0,assistants.size()-assistantWindow);
        List<AssistantMessage> recent=assistants.subList(fromIndex,assistants.size());

        AssistantMessage last=recent.get(recent.size()-1);
        Fingerprint lastFingerprint=fingerprint(last);
        if (lastFingerprint.value().isBlank()) {
            return Optional.empty();
        }

        int previousOccurrences = 0;
        for (int i = 0; i < recent.size() - 1; i++) {
            if (lastFingerprint.equals(fingerprint(recent.get(i)))) {
                previousOccurrences++;
            }
        }

        if (previousOccurrences < duplicateThreshold) {
            return Optional.empty();
        }

        LoopSignal.Type type = last.hasToolCalls()
                ? LoopSignal.Type.REPEATED_TOOL_CALL
                : LoopSignal.Type.REPEATED_TEXT;

        return Optional.of(new LoopSignal(
                type,
                lastFingerprint.value(),
                previousOccurrences));

    }

    //有工具调用时，优先比较工具指纹，而不是空的助手文本
    //精确指纹只能发现相同内容，不能基于语义进行判断，后续可以考虑使用 embedding 来进行语义相似度判断
    private Fingerprint fingerprint(AssistantMessage message){
        if(message.hasToolCalls()){
            String toolCalls=message.getToolCalls().stream()
                    .map(call -> call.name() + ":" + normalizeArguments(
                            call.arguments()))
                    .collect(Collectors.joining("|"));
            return new Fingerprint("tool:"+toolCalls);
        }
        return new Fingerprint("text:"+normalizeArguments(message.getText()));
    }

    private String normalizeText(String text) {
        if (text == null) {
            return "";
        }
        return text.strip()
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
    }

    private String normalizeArguments(String arguments) {
        if (arguments == null) {
            return "";
        }
        // 教学版先忽略 JSON 中无意义的空白。
        return arguments.replaceAll("\\s+", "");
    }

    private record Fingerprint(String value) {
    }
}
