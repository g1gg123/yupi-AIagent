package com.yupi.yuaiagent.service;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ConversationMemoryService {
    private final ChatMemory chatMemory;

    public ConversationMemoryService(ChatMemory chatMemory) {
        this.chatMemory = chatMemory;
    }

    public void clear(String chatId){
        chatMemory.clear(chatId);
        log.info("系统清除了id为{}的上下文",chatId);
    }
}
