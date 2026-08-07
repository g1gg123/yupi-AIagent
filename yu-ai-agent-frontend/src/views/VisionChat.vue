<template>
  <ChatRoom
    title="AI 识图助手"
    emptyText="上传图片或输入图片描述，让 AI 帮你理解图片内容。"
    placeholder="描述你想了解的内容，或直接上传图片…"
    accent="#7c3aed"
    imageMode
    :start="start"
  />
</template>

<script setup>
import ChatRoom from '../components/ChatRoom.vue'
import { chatWithVisionAppSse, generateChatId } from '../api/index.js'

const chatId = generateChatId()

const start = (message, images, handlers) => {
  return chatWithVisionAppSse(message, images, chatId, handlers)
}
</script>
