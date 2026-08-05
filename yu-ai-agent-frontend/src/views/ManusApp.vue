<template>
  <ChatRoom
    title="AI 超级智能体"
    accent="#1f6f6b"
    mode="steps"
    empty-text="给我一个目标，我会拆解步骤、调用工具，一步步完成任务。"
    :start="startChat"
  />
</template>

<script setup>
import ChatRoom from '../components/ChatRoom.vue'
import { chatWithManus } from '../api'

function startChat(message, handlers) {
  return chatWithManus(message, handlers)
}
</script>
