<template>
  <div class="chat-page">
    <!-- 顶部栏 -->
    <header class="chat-header" :style="{ borderTopColor: accent }">
      <button class="back" type="button" @click="goHome">← 返回主页</button>
      <div class="titles">
        <h1>{{ title }}</h1>
        <p v-if="chatId" class="chat-id">聊天室 ID：{{ chatId }}</p>
      </div>
      <span class="status" :class="{ live: streaming }">
        {{ streaming ? 'AI 正在回复…' : '就绪' }}
      </span>
      <span v-if="pendingQuestion" class="status waiting">
        等待用户输入…
      </span>
    </header>

    <!-- 聊天记录 -->
    <main ref="listEl" class="message-list">
      <div v-if="messages.length === 0" class="empty">
        <p class="empty-title">{{ title }}</p>
        <p class="empty-sub">{{ emptyText }}</p>
      </div>

      <div
        v-for="m in messages"
        :key="m.id"
        class="row"
        :class="m.role"
      >
        <div class="avatar" :style="m.role === 'ai' ? { background: accent } : {}">
          {{ m.role === 'user' ? '我' : 'AI' }}
        </div>
        <div class="bubble">
          <span v-if="m.stepNo" class="step-tag" :style="{ color: accent }">
            步骤 {{ m.stepNo }}
          </span>
          <span>{{ m.content }}</span>
          <div v-if="m.images?.length" class="image-preview-list in-message">
            <img
              v-for="(img, idx) in m.images"
              :key="idx"
              :src="img.preview"
              class="image-preview"
              alt="attached image"
            />
          </div>
          <span v-if="m.streaming" class="cursor">▍</span>
        </div>
      </div>
    </main>

    <!-- 输入框 -->
    <footer v-if="!pendingQuestion" class="composer">
      <div class="composer-main">
        <div v-if="imageMode" class="image-tools">
          <button
            type="button"
            class="icon-btn"
            title="上传图片"
            @click="fileInput.click()"
          >
            📎
          </button>
          <button
            type="button"
            class="icon-btn"
            title="图片 URL"
            @click="addUrlImage"
          >
            🔗
          </button>
          <input
            ref="fileInput"
            type="file"
            accept="image/*"
            multiple
            style="display: none"
            @change="onFileChange"
          />
        </div>
        <textarea
          ref="inputEl"
          v-model="draft"
          rows="1"
          :placeholder="placeholder"
          @keydown.enter.exact.prevent="submit"
        ></textarea>
        <button
          v-if="!streaming"
          type="button"
          class="send"
          :style="{ background: accent }"
          :disabled="imageMode ? (!draft.trim() && !attachedImages.length) : !draft.trim()"
          @click="submit"
        >
          发送
        </button>
        <button v-else type="button" class="send stop" @click="stop">停止</button>
      </div>
      <div v-if="imageMode && attachedImages.length" class="image-preview-list">
        <div
          v-for="(img, idx) in attachedImages"
          :key="idx"
          class="image-preview"
        >
          <img :src="img.preview" alt="preview" />
          <button type="button" class="remove-btn" @click="removeImage(idx)">×</button>
        </div>
      </div>
    </footer>

    <!-- 人机交互输入 -->
    <footer v-else class="composer human-input">
      <div class="human-input-prompt">
        <strong>AI 需要你的帮助：</strong>
        <p>{{ pendingQuestion.question }}</p>
      </div>
      <div class="composer-main">
        <textarea
          v-model="humanAnswer"
          rows="1"
          :placeholder="`请输入回答（超时时间：${pendingQuestion.timeoutSeconds} 秒）`"
          @keydown.enter.exact.prevent="submitHumanAnswer"
        ></textarea>
        <button
          type="button"
          class="send"
          :style="{ background: accent }"
          :disabled="!humanAnswer.trim()"
          @click="submitHumanAnswer"
        >
          提交
        </button>
      </div>
    </footer>
  </div>
</template>

<script setup>
import { nextTick, onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import { answerQuestion } from '../api'

const props = defineProps({
  title: { type: String, required: true },
  chatId: { type: String, default: '' },
  accent: { type: String, default: '#c2473a' },
  emptyText: { type: String, default: '输入消息，开始对话吧。' },
  placeholder: { type: String, default: '输入消息，Enter 发送，Shift + Enter 换行' },
  /**
   * 输出模式：
   * stream —— 所有流式内容汇入同一个 AI 气泡（恋爱大师）
   * steps  —— 每条 SSE 消息作为一个步骤，单独一个气泡（超级智能体）
   */
  mode: { type: String, default: 'stream' },
  /**
   * 发起一次流式对话。
   * (message: string, handlers: { onToken, onDone, onError }) => abortFn
   * 启用 imageMode 时签名为 (message, images, handlers) => abortFn
   */
  start: { type: Function, required: true },
  /** 是否启用图片上传/URL 输入的多模态模式 */
  imageMode: { type: Boolean, default: false },
})

const router = useRouter()
const messages = ref([])
const draft = ref('')
const streaming = ref(false)
const listEl = ref(null)
const inputEl = ref(null)
const fileInput = ref(null)
const attachedImages = ref([])
const pendingQuestion = ref(null)
const humanAnswer = ref('')

let seq = 0
let abortCurrent = null
let typingCleanup = null

function goHome() {
  stop()
  router.push('/')
}

function scrollToBottom() {
  nextTick(() => {
    const el = listEl.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

function onFileChange(e) {
  const files = e.target.files
  if (!files) return
  for (const file of files) {
    const reader = new FileReader()
    reader.onload = (ev) => {
      const full = ev.target.result || ''
      const base64 = full.split(',')[1] || ''
      attachedImages.value.push({
        type: 'base64',
        content: base64,
        mimeType: file.type || 'image/jpeg',
      })
    }
    reader.readAsDataURL(file)
  }
  e.target.value = ''
}

function addUrlImage() {
  const url = window.prompt('请输入图片 URL：')
  if (!url || !url.trim()) return
  attachedImages.value.push({
    type: 'url',
    content: url.trim(),
    mimeType: 'image/jpeg',
  })
}

function removeImage(idx) {
  attachedImages.value.splice(idx, 1)
}

function submit() {
  const text = draft.value.trim()
  if (props.imageMode) {
    if ((!text && !attachedImages.value.length) || streaming.value) return
  } else {
    if (!text || streaming.value) return
  }

  const userImages = attachedImages.value.map((img) => ({
    ...img,
    preview: img.type === 'base64'
      ? `data:${img.mimeType || 'image/jpeg'};base64,${img.content}`
      : img.content,
  }))
  messages.value.push({
    id: ++seq,
    role: 'user',
    content: text,
    stepNo: 0,
    images: userImages,
  })
  const imagesToSend = props.imageMode
    ? attachedImages.value.map(({ type, content, mimeType }) => ({ type, content, mimeType }))
    : []
  attachedImages.value = []
  draft.value = ''
  streaming.value = true

  const isSteps = props.mode === 'steps'
  let aiMsg = null // 当前正在打字的 AI 气泡
  let stepNo = 0 // 步骤序号（steps 模式）
  let pending = '' // 待打出的字符
  let streamEnded = false // SSE 流是否已结束
  let hasError = null // 流错误信息
  let typeTimer = null

  const newAiBubble = () => {
    aiMsg = {
      id: ++seq,
      role: 'ai',
      content: '',
      streaming: true,
      stepNo: isSteps ? ++stepNo : 0,
    }
    messages.value.push(aiMsg)
    scrollToBottom()
  }

  // 立即打出缓冲区剩余内容（上一步骤定型时用）
  const flushPending = () => {
    if (aiMsg && pending) {
      aiMsg.content += pending
      pending = ''
    }
  }

  // stream 模式：一开始就建好唯一的气泡；steps 模式：等第一条 SSE 消息再建
  if (!isSteps) newAiBubble()
  scrollToBottom()

  const finish = () => {
    typeTimer && clearTimeout(typeTimer)
    typeTimer = null
    flushPending()
    if (aiMsg) aiMsg.streaming = false
    streaming.value = false
    abortCurrent = null
    if (hasError) {
      // 当前气泡为空则复用，否则单独追加一个错误气泡
      if (aiMsg && !aiMsg.content) {
        aiMsg.content = `出错了：${hasError}`
      } else {
        messages.value.push({
          id: ++seq,
          role: 'ai',
          content: `出错了：${hasError}`,
          streaming: false,
          stepNo: 0,
        })
      }
    } else if (!aiMsg) {
      messages.value.push({ id: ++seq, role: 'ai', content: '（无回复内容）', streaming: false, stepNo: 0 })
    } else if (!aiMsg.content) {
      aiMsg.content = '（无回复内容）'
    }
    scrollToBottom()
    nextTick(() => inputEl.value?.focus())
  }

  const typeTick = () => {
    if (pending.length > 0 && aiMsg) {
      // 缓冲区积压越多，每次打出的字越多，避免长回复越拖越久
      const n = Math.max(1, Math.ceil(pending.length / 25))
      aiMsg.content += pending.slice(0, n)
      pending = pending.slice(n)
      scrollToBottom()
      typeTimer = setTimeout(typeTick, 32)
    } else if (streamEnded) {
      finish()
    } else {
      // 缓冲区打空但流未结束，等待下一批数据
      typeTimer = setTimeout(typeTick, 80)
    }
  }
  typeTimer = setTimeout(typeTick, 32)
  typingCleanup = () => {
    typeTimer && clearTimeout(typeTimer)
    typeTimer = null
  }

  const handlers = {
    onToken(token) {
      if (isSteps) {
        // 新步骤到来：上一步立即补完定型，另起一个气泡
        flushPending()
        if (aiMsg) aiMsg.streaming = false
        newAiBubble()
      }
      pending += token
    },
    onEvent(event, payload) {
      if (event === 'HUMAN_INPUT_REQUIRED') {
        flushPending()
        if (aiMsg) aiMsg.streaming = false
        pendingQuestion.value = payload
      }
    },
    onDone() {
      streamEnded = true
    },
    onError(err) {
      hasError = err?.message || '请求失败，请确认后端服务已启动'
      streamEnded = true
    },
  }

  abortCurrent = props.imageMode
    ? props.start(text, imagesToSend, handlers)
    : props.start(text, handlers)
}

function stop() {
  abortCurrent?.()
  abortCurrent = null
  typingCleanup?.()
  typingCleanup = null
  streaming.value = false
  pendingQuestion.value = null
  humanAnswer.value = ''
  for (const m of messages.value) {
    if (m.role === 'ai') m.streaming = false
  }
}

async function submitHumanAnswer() {
  const answer = humanAnswer.value.trim()
  if (!answer || !pendingQuestion.value) return

  const { questionId, question } = pendingQuestion.value
  pendingQuestion.value = null
  humanAnswer.value = ''

  messages.value.push({
    id: ++seq,
    role: 'user',
    content: answer,
    stepNo: 0,
  })
  scrollToBottom()

  try {
    await answerQuestion(questionId, answer)
  } catch (err) {
    messages.value.push({
      id: ++seq,
      role: 'ai',
      content: `提交回答失败：${err?.message || '请检查网络'}`,
      streaming: false,
      stepNo: 0,
    })
    streaming.value = false
  }
}

onBeforeUnmount(stop)
</script>

<style scoped>
.chat-page {
  height: 100%;
  display: flex;
  flex-direction: column;
  max-width: 860px;
  margin: 0 auto;
  background: var(--paper);
}

/* 顶部 */
.chat-header {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 14px 20px;
  border-bottom: 1px solid var(--line);
  border-top: 3px solid var(--accent);
  background: #fff;
}

.back {
  border: 1px solid var(--line);
  background: #fff;
  border-radius: 8px;
  padding: 6px 12px;
  font-size: 13px;
  color: var(--ink-soft);
  white-space: nowrap;
}

.back:hover {
  color: var(--ink);
  border-color: var(--ink-soft);
}

.titles {
  flex: 1;
  min-width: 0;
}

.titles h1 {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
}

.chat-id {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--ink-soft);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.status {
  font-size: 12px;
  color: var(--ink-soft);
  white-space: nowrap;
}

.status.live {
  color: var(--accent);
  font-weight: 600;
}

/* 消息区 */
.message-list {
  flex: 1;
  overflow-y: auto;
  padding: 24px 20px;
}

.empty {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--ink-soft);
}

.empty-title {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  color: var(--ink);
}

.empty-sub {
  margin: 10px 0 0;
  font-size: 14px;
}

.row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 18px;
}

.row.user {
  flex-direction: row-reverse;
}

.avatar {
  flex: none;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: var(--ink);
}

.row.user .avatar {
  background: #fff;
  color: var(--ink);
  border: 1px solid var(--line);
}

.bubble {
  max-width: 72%;
  padding: 10px 14px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}

.row.ai .bubble {
  background: #fff;
  border: 1px solid var(--line);
  border-top-left-radius: 4px;
}

.row.user .bubble {
  background: var(--ink);
  color: #f5f2ec;
  border-top-right-radius: 4px;
}

.cursor {
  display: inline-block;
  margin-left: 2px;
  animation: blink 0.9s steps(2) infinite;
  color: var(--accent);
}

.step-tag {
  display: block;
  margin-bottom: 4px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

@keyframes blink {
  50% {
    opacity: 0;
  }
}

/* 输入区 */
.composer {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 14px 20px 18px;
  border-top: 1px solid var(--line);
  background: #fff;
}

.composer-main {
  display: flex;
  gap: 10px;
}

.composer-main textarea {
  flex: 1;
  resize: none;
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 11px 14px;
  font-size: 14px;
  font-family: inherit;
  line-height: 1.5;
  outline: none;
  background: var(--paper);
}

.composer-main textarea:focus {
  border-color: var(--ink-soft);
  background: #fff;
}

.send {
  border: none;
  border-radius: 10px;
  padding: 0 22px;
  font-size: 14px;
  font-weight: 600;
  color: var(--accent-ink);
}

.send:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.send.stop {
  background: var(--ink);
}

.image-tools {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.icon-btn {
  width: 34px;
  height: 34px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: #fff;
  font-size: 16px;
  cursor: pointer;
}

.icon-btn:hover {
  border-color: var(--accent);
}

.image-preview-list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.image-preview {
  position: relative;
  width: 64px;
  height: 64px;
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid var(--line);
  flex: none;
}

.image-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.in-message {
  margin-top: 8px;
}

.remove-btn {
  position: absolute;
  top: 2px;
  right: 2px;
  width: 18px;
  height: 18px;
  border: none;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.6);
  color: #fff;
  font-size: 12px;
  line-height: 1;
  cursor: pointer;
}

/* 人机交互输入 */
.composer.human-input {
  background: #fffbeb;
  border-top-color: #f59e0b;
}

.human-input-prompt {
  margin-bottom: 10px;
  font-size: 14px;
  line-height: 1.6;
  color: var(--ink);
}

.human-input-prompt strong {
  color: var(--accent);
}

.human-input-prompt p {
  margin: 6px 0 0;
  white-space: pre-wrap;
  word-break: break-word;
}

.status.waiting {
  color: #f59e0b;
  font-weight: 600;
}
</style>

