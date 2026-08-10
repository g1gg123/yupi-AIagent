<template>
  <div class="chat-page">
    <!-- 顶部栏 -->
    <header class="chat-header">
      <button class="back" type="button" @click="goHome">← 返回主页</button>
      <div class="titles">
        <h1>AI 超级智能体 · 规划工作流</h1>
        <p class="chat-id">Planner 生成计划，领域 Agent 逐步执行，失败自动重试 / 重规划</p>
      </div>
      <span class="status" :class="{ live: running }">
        {{ running ? '工作流执行中…' : '就绪' }}
      </span>
      <span v-if="pendingQuestion" class="status waiting">
        等待用户输入…
      </span>
    </header>

    <!-- 主区域 -->
    <main ref="listEl" class="message-list">
      <div v-if="rounds.length === 0" class="empty">
        <p class="empty-title">AI 超级智能体 · 规划工作流</p>
        <p class="empty-sub">给我一个目标，我会先规划步骤，再委派领域 Agent 逐步执行。</p>
      </div>

      <div v-for="round in rounds" :key="round.id" class="round">
        <!-- 用户目标 -->
        <div class="row user">
          <div class="avatar">我</div>
          <div class="bubble">{{ round.goal }}</div>
        </div>

        <!-- 执行中 -->
        <div v-if="round.loading" class="loading-card">
          <span class="pulse"></span>
          工作流执行中，请稍候（规划与多步执行可能需要几分钟）…
        </div>

        <template v-else-if="round.result">
          <!-- 计划概要 -->
          <section v-if="round.result.plan" class="plan-summary">
            <div class="plan-head">
              <span class="badge" :class="round.result.success ? 'ok' : 'fail'">
                {{ round.result.success ? '执行成功' : '执行失败' }}
              </span>
              <h2>{{ round.result.plan.goal }}</h2>
            </div>
            <div class="plan-meta">
              <span>计划版本 v{{ round.result.plan.version }}</span>
              <span>重规划 {{ round.result.plan.replanCount }} 次</span>
              <span>共 {{ (round.result.plan.steps || []).length }} 步</span>
            </div>
          </section>

          <!-- 步骤时间线 -->
          <ol v-if="round.result.plan && (round.result.plan.steps || []).length" class="timeline">
            <li v-for="(step, i) in round.result.plan.steps" :key="step.id || i" class="step">
              <div class="step-head">
                <span class="step-index">{{ i + 1 }}</span>
                <div class="step-title">
                  <p class="step-desc">{{ step.description }}</p>
                  <div class="step-tags">
                    <span v-if="step.agentName" class="tag agent">{{ step.agentName }}</span>
                    <span class="tag st" :data-status="step.status">{{ statusText(step.status) }}</span>
                    <span v-if="step.retryCount > 0" class="tag retry">重试 {{ step.retryCount }} 次</span>
                  </div>
                </div>
              </div>
              <p v-if="step.lastError" class="step-error">最近错误：{{ step.lastError }}</p>
              <div v-if="step.result" class="step-result">
                <button type="button" class="toggle" @click="toggle(round.id, step.id || i)">
                  {{ isExpanded(round.id, step.id || i) ? '收起步骤结果 ▲' : '查看步骤结果 ▼' }}
                </button>
                <pre v-if="isExpanded(round.id, step.id || i)">{{ step.result }}</pre>
              </div>
            </li>
          </ol>

          <!-- 最终结果 -->
          <section class="final-card" :class="round.result.success ? 'ok' : 'fail'">
            <h3>{{ round.result.success ? '汇总输出' : '失败原因' }}</h3>
            <p>{{ round.result.success ? (round.result.output || '（无输出）') : (round.result.error || '未知错误') }}</p>
          </section>
        </template>

        <!-- HTTP 层失败 -->
        <div v-else class="error-card">请求失败：{{ round.httpError }}</div>
      </div>
    </main>

    <!-- 输入栏 -->
    <footer v-if="!pendingQuestion" class="composer">
      <div class="composer-main">
        <textarea
          ref="inputEl"
          v-model="draft"
          rows="1"
          placeholder="输入目标，Enter 发送，Shift + Enter 换行"
          @keydown.enter.exact.prevent="submit"
        ></textarea>
        <button
          type="button"
          class="send"
          :disabled="!draft.trim() || running"
          @click="submit"
        >
          {{ running ? '执行中…' : '发送' }}
        </button>
      </div>
    </footer>

    <!-- 人机交互输入：智能体通过 askHuman 提问时显示 -->
    <footer v-else class="composer human-input">
      <div class="human-input-prompt">
        <strong>AI 需要你的帮助：</strong>
        <p>{{ pendingQuestion.question }}</p>
        <p v-if="answerError" class="answer-error">{{ answerError }}</p>
      </div>
      <div class="composer-main">
        <textarea
          v-model="humanAnswer"
          rows="1"
          placeholder="请输入回答（服务端等待超时 5 分钟）"
          @keydown.enter.exact.prevent="submitHumanAnswer"
        ></textarea>
        <button
          type="button"
          class="send"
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
import { answerQuestion, chatWithSuperAgent, getPendingQuestion } from '../api'

const router = useRouter()
const draft = ref('')
const running = ref(false)
const rounds = ref([])
const listEl = ref(null)
const inputEl = ref(null)
const expanded = ref(new Set())
const pendingQuestion = ref(null)
const humanAnswer = ref('')
const answerError = ref('')
let seq = 0
let pollTimer = null

const STATUS_TEXT = {
  NOT_STARTED: '未开始',
  IN_PROGRESS: '执行中',
  COMPLETED: '已完成',
  BLOCKED: '受阻',
}
function statusText(s) {
  return STATUS_TEXT[s] || s || '未知'
}

function keyOf(roundId, stepKey) {
  return `${roundId}:${stepKey}`
}
function isExpanded(roundId, stepKey) {
  return expanded.value.has(keyOf(roundId, stepKey))
}
function toggle(roundId, stepKey) {
  const k = keyOf(roundId, stepKey)
  const next = new Set(expanded.value)
  if (next.has(k)) next.delete(k)
  else next.add(k)
  expanded.value = next
}

function goHome() {
  router.push('/')
}
function scrollToBottom() {
  nextTick(() => {
    const el = listEl.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

// 工作流执行中轮询 askHuman 待回答问题
async function pollOnce() {
  try {
    const q = await getPendingQuestion()
    // 已有待回答问题且未被回答时，以后端返回为准（可能是新问题）
    pendingQuestion.value = q
  } catch {
    // 轮询失败（如后端重启）忽略，等待下一轮
  }
}
function startPolling() {
  stopPolling()
  pollOnce()
  pollTimer = setInterval(pollOnce, 2000)
}
function stopPolling() {
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

async function submit() {
  const text = draft.value.trim()
  if (!text || running.value) return
  draft.value = ''
  const round = { id: ++seq, goal: text, loading: true, result: null, httpError: null }
  rounds.value.push(round)
  running.value = true
  scrollToBottom()
  startPolling()
  try {
    const res = await chatWithSuperAgent(text)
    round.result = res.data
  } catch (err) {
    round.httpError = err?.response?.data?.message || err?.message || '请确认后端服务已启动'
  } finally {
    stopPolling()
    pendingQuestion.value = null
    humanAnswer.value = ''
    answerError.value = ''
    round.loading = false
    running.value = false
    scrollToBottom()
    nextTick(() => inputEl.value?.focus())
  }
}

async function submitHumanAnswer() {
  const answer = humanAnswer.value.trim()
  if (!answer || !pendingQuestion.value) return
  const { questionId } = pendingQuestion.value
  answerError.value = ''
  try {
    await answerQuestion(questionId, answer)
    pendingQuestion.value = null
    humanAnswer.value = ''
  } catch (err) {
    if (err?.response?.status === 410) {
      answerError.value = '问题已超时，智能体可能已跳过该步骤'
      pendingQuestion.value = null
      humanAnswer.value = ''
    } else {
      answerError.value = `提交失败：${err?.message || '请检查网络'}`
    }
  }
}

onBeforeUnmount(stopPolling)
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
  border-top: 3px solid #2d6a4f;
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
  color: #2d6a4f;
  font-weight: 600;
}

/* 主区域 */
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

.round {
  margin-bottom: 28px;
}

/* 用户目标气泡 */
.row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 14px;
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
  background: #fff;
  color: var(--ink);
  border: 1px solid var(--line);
}

.bubble {
  max-width: 72%;
  padding: 10px 14px;
  border-radius: 12px;
  border-top-right-radius: 4px;
  font-size: 14px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
  background: var(--ink);
  color: #f5f2ec;
}

/* 执行中 */
.loading-card {
  display: flex;
  align-items: center;
  gap: 10px;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 14px 16px;
  font-size: 14px;
  color: var(--ink-soft);
}

.pulse {
  flex: none;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #2d6a4f;
  animation: pulse 1.2s ease-in-out infinite;
}

@keyframes pulse {
  50% {
    opacity: 0.25;
    transform: scale(0.8);
  }
}

/* 计划概要 */
.plan-summary {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 16px 18px;
  margin-bottom: 14px;
}

.plan-head {
  display: flex;
  align-items: center;
  gap: 10px;
}

.plan-head h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
}

.badge {
  flex: none;
  font-size: 12px;
  font-weight: 700;
  padding: 3px 10px;
  border-radius: 999px;
  color: #fff;
}

.badge.ok {
  background: #2d6a4f;
}

.badge.fail {
  background: #b3261e;
}

.plan-meta {
  margin-top: 8px;
  display: flex;
  gap: 16px;
  font-size: 12px;
  color: var(--ink-soft);
}

/* 步骤时间线 */
.timeline {
  list-style: none;
  margin: 0 0 14px;
  padding: 0 0 0 14px;
  border-left: 2px solid var(--line);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.step {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 14px 16px;
}

.step-head {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.step-index {
  flex: none;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: #2d6a4f;
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.step-title {
  flex: 1;
  min-width: 0;
}

.step-desc {
  margin: 2px 0 8px;
  font-size: 14px;
  line-height: 1.6;
}

.step-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.tag {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 6px;
  border: 1px solid var(--line);
  color: var(--ink-soft);
  background: var(--paper);
}

.tag.agent {
  color: #2d6a4f;
  border-color: #2d6a4f33;
  background: #2d6a4f0f;
}

.tag.st[data-status='COMPLETED'] {
  color: #15803d;
  border-color: #15803d33;
  background: #15803d0f;
}

.tag.st[data-status='IN_PROGRESS'] {
  color: #1d4ed8;
  border-color: #1d4ed833;
  background: #1d4ed80f;
}

.tag.st[data-status='BLOCKED'] {
  color: #b3261e;
  border-color: #b3261e33;
  background: #b3261e0f;
}

.tag.retry {
  color: #b45309;
  border-color: #b4530933;
  background: #b453090f;
}

.step-error {
  margin: 10px 0 0;
  font-size: 12px;
  color: #b3261e;
  white-space: pre-wrap;
  word-break: break-word;
}

.step-result {
  margin-top: 10px;
}

.toggle {
  border: none;
  background: none;
  padding: 0;
  font-size: 12px;
  font-weight: 600;
  color: #2d6a4f;
}

.step-result pre {
  margin: 8px 0 0;
  padding: 10px 12px;
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: 8px;
  font-size: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
  max-height: 320px;
  overflow-y: auto;
}

/* 最终结果 */
.final-card {
  border-radius: 12px;
  padding: 16px 18px;
  border: 1px solid var(--line);
  background: #fff;
}

.final-card.ok {
  border-left: 4px solid #2d6a4f;
}

.final-card.fail {
  border-left: 4px solid #b3261e;
}

.final-card h3 {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 700;
}

.final-card p {
  margin: 0;
  font-size: 14px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}

/* 请求失败 */
.error-card {
  background: #fff;
  border: 1px solid #b3261e55;
  border-left: 4px solid #b3261e;
  border-radius: 12px;
  padding: 14px 16px;
  font-size: 14px;
  color: #b3261e;
}

/* 输入区 */
.composer {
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
  color: #fff;
  background: #2d6a4f;
}

.send:disabled {
  opacity: 0.45;
  cursor: not-allowed;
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
  color: #b45309;
}

.human-input-prompt p {
  margin: 6px 0 0;
  white-space: pre-wrap;
  word-break: break-word;
}

.human-input-prompt .answer-error {
  color: #b3261e;
  font-size: 12px;
}

.status.waiting {
  color: #f59e0b;
  font-weight: 600;
}
</style>
