import axios from 'axios'

/**
 * 接口前缀：开发环境经 Vite 代理转发到 http://localhost:8123/api
 * 若后端已配置 CORS，也可直接写 'http://localhost:8123/api'
 */
export const API_PREFIX = '/api'

/** 通用 Axios 实例（普通 HTTP 请求使用） */
export const request = axios.create({
  baseURL: API_PREFIX,
  timeout: 30000,
})

/** 生成聊天室 id，用于区分不同会话 */
export function generateChatId() {
  if (window.crypto?.randomUUID) {
    return window.crypto.randomUUID()
  }
  return `chat_${Date.now()}_${Math.random().toString(36).slice(2, 10)}`
}

/**
 * 解析一个 SSE 事件块。
 * 同时支持 `event:` 与 `data:` 行，未指定事件名时默认为 `message`。
 */
const parseEvent = (raw) => {
  const lines = raw.split(/\r?\n/)
  let event = 'message'
  const dataLines = []
  for (const line of lines) {
    if (line.startsWith('event:')) {
      event = line.slice(6).replace(/^ /, '')
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5).replace(/^ /, ''))
    }
  }
  const data = dataLines.length ? dataLines.join('\n') : null
  return { event, data }
}

/**
 * SSE 流式请求通用方法。
 * 浏览器端 Axios 基于 XHR，无法逐块读取 text/event-stream，
 * 因此 SSE 使用 fetch + ReadableStream 实现，实时解析 data: 事件。
 *
 * @param {string} path 接口路径，如 /love_app/chat/sse
 * @param {object} params query 参数
 * @param {object} handlers { onToken, onEvent, onDone, onError }
 *   onEvent(eventName, payload) 用于处理命名事件，如 HUMAN_INPUT_REQUIRED
 * @returns {() => void} 中止函数，调用后停止接收流
 */
export function sseStream(path, params, { onToken, onEvent, onDone, onError } = {}) {
  const controller = new AbortController()
  const query = new URLSearchParams(params).toString()
  const url = `${API_PREFIX}${path}?${query}`

  ;(async () => {
    try {
      const res = await fetch(url, {
        method: 'GET',
        headers: { Accept: 'text/event-stream' },
        signal: controller.signal,
      })
      if (!res.ok || !res.body) {
        throw new Error(`请求失败：HTTP ${res.status}`)
      }
      const reader = res.body.getReader()
      const decoder = new TextDecoder('utf-8')
      let buffer = ''
      for (;;) {
        const { done, value } = await reader.read()
        if (done) break
        buffer += decoder.decode(value, { stream: true })
        const events = buffer.split(/\r?\n\r?\n/)
        buffer = events.pop() ?? ''
        for (const evt of events) {
          const { event, data } = parseEvent(evt)
          if (data === null || data === '') continue
          if (event === 'HUMAN_INPUT_REQUIRED') {
            onEvent?.(event, JSON.parse(data))
          } else {
            onToken?.(data)
          }
        }
      }
      // 处理缓冲区中可能残留的尾部事件
      const tail = parseEvent(buffer)
      if (tail.data) {
        if (tail.event === 'HUMAN_INPUT_REQUIRED') {
          onEvent?.(tail.event, JSON.parse(tail.data))
        } else {
          onToken?.(tail.data)
        }
      }
      onDone?.()
    } catch (err) {
      if (err?.name === 'AbortError') {
        onDone?.()
      } else {
        onError?.(err)
      }
    }
  })()

  return () => controller.abort()
}

/** AI 恋爱大师：SSE 流式对话 */
export function chatWithLoveAppSse(message, chatId, handlers) {
  return sseStream('/ai/love_app/chat/sse', { message, chatId }, handlers)
}

/** AI 超级智能体：SSE 流式对话 */
export function chatWithManus(message, handlers) {
  return sseStream('/ai/manus/chat', { message }, handlers)
}

/**
 * 提交 askHuman 问题的用户回答。
 *
 * @param {string} questionId 问题 ID
 * @param {string} answer 用户回答
 */
export function answerQuestion(questionId, answer) {
  return request.post(`/questions/${questionId}/answer`, { answer })
}

/**
 * SSE 流式 POST 请求通用方法。
 * 与 sseStream 类似，但使用 POST + JSON body 发送数据，用于需要传递
 * 较大/复杂参数（如 base64 图片数组）的接口。
 *
 * @param {string} path 接口路径
 * @param {object} body 请求体
 * @param {object} handlers { onToken, onEvent, onDone, onError }
 * @returns {() => void} 中止函数
 */
export function ssePostStream(path, body, { onToken, onEvent, onDone, onError } = {}) {
  const controller = new AbortController()
  const url = `${API_PREFIX}${path}`

  ;(async () => {
    try {
      const res = await fetch(url, {
        method: 'POST',
        headers: {
          Accept: 'text/event-stream',
          'Content-Type': 'application/json',
        },
        body: JSON.stringify(body),
        signal: controller.signal,
      })
      if (!res.ok || !res.body) {
        throw new Error(`请求失败：HTTP ${res.status}`)
      }
      const reader = res.body.getReader()
      const decoder = new TextDecoder('utf-8')
      let buffer = ''
      for (;;) {
        const { done, value } = await reader.read()
        if (done) break
        buffer += decoder.decode(value, { stream: true })
        const events = buffer.split(/\r?\n\r?\n/)
        buffer = events.pop() ?? ''
        for (const evt of events) {
          const { event, data } = parseEvent(evt)
          if (data === null || data === '') continue
          if (event === 'HUMAN_INPUT_REQUIRED') {
            onEvent?.(event, JSON.parse(data))
          } else {
            onToken?.(data)
          }
        }
      }
      const tail = parseEvent(buffer)
      if (tail.data) {
        if (tail.event === 'HUMAN_INPUT_REQUIRED') {
          onEvent?.(tail.event, JSON.parse(tail.data))
        } else {
          onToken?.(tail.data)
        }
      }
      onDone?.()
    } catch (err) {
      if (err?.name === 'AbortError') {
        onDone?.()
      } else {
        onError?.(err)
      }
    }
  })()

  return () => controller.abort()
}

export function chatWithVisionAppSse(message, images, chatId, handlers) {
  return ssePostStream('/ai/vision/chat/sse', { message, images, chatId }, handlers)
}

/**
 * AI 超级智能体（规划工作流）：一次性返回完整执行结果。
 * 后端同步执行整个 PlanningFlow（规划→委派执行→重试/重规划），耗时较长，放宽超时。
 *
 * @param {string} message 用户目标
 * @returns {Promise<AxiosResponse<{success:boolean, plan:object|null, output:string|null, error:string|null}>>}
 */
export function chatWithSuperAgent(message) {
  return request.get('/ai/super_agent/chat', {
    params: { message },
    timeout: 600000,
  })
}

/**
 * 轮询当前待回答的 askHuman 问题（用于一次性同步的工作流接口）。
 * 无待回答问题时后端返回 204，此函数返回 null。
 *
 * @returns {Promise<{questionId: string, question: string} | null>}
 */
export function getPendingQuestion() {
  return request
    .get('/questions/pending', {
      validateStatus: (status) => status === 200 || status === 204,
    })
    .then((res) => (res.status === 200 ? res.data : null))
}
