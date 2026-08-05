<template>
  <ChatRoom
    title="AI 恋爱大师"
    :chat-id="chatId"
    accent="#c2473a"
    empty-text="恋爱难题、情感困惑，说出来，AI 恋爱大师为你支招。"
    :start="startChat"
  />
</template>

<script setup>
import { ref } from 'vue'
import ChatRoom from '../components/ChatRoom.vue'
import { chatWithLoveAppSse, generateChatId } from '../api'

// 进入页面即生成聊天室 id，用于区分不同会话
const chatId = ref(generateChatId())

function startChat(message, handlers) {
  return chatWithLoveAppSse(message, chatId.value, handlers)
}
</script>
