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
 * SSE 流式请求通用方法。
 * 浏览器端 Axios 基于 XHR，无法逐块读取 text/event-stream，
 * 因此 SSE 使用 fetch + ReadableStream 实现，实时解析 data: 事件。
 *
 * @param {string} path 接口路径，如 /love_app/chat/sse
 * @param {object} params query 参数
 * @param {object} handlers { onToken, onDone, onError }
 * @returns {() => void} 中止函数，调用后停止接收流
 */
export function sseStream(path, params, { onToken, onDone, onError } = {}) {
  const controller = new AbortController()
  const query = new URLSearchParams(params).toString()
  const url = `${API_PREFIX}${path}?${query}`

  const parseChunk = (raw) => {
    // SSE 事件以空行分隔，可能携带多行 data:
    const lines = raw.split(/\r?\n/)
    const dataLines = []
    for (const line of lines) {
      if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).replace(/^ /, ''))
      }
    }
    return dataLines.length ? dataLines.join('\n') : null
  }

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
          const data = parseChunk(evt)
          if (data !== null && data !== '') onToken?.(data)
        }
      }
      // 处理缓冲区中可能残留的尾部事件
      const tail = parseChunk(buffer)
      if (tail) onToken?.(tail)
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

/** 多模态图片对话：SSE 流式 */

/**
 * SSE 流式 POST 请求通用方法。
 * 与 sseStream 类似，但使用 POST + JSON body 发送数据，用于需要传递
 * 较大/复杂参数（如 base64 图片数组）的接口。
 *
 * @param {string} path 接口路径
 * @param {object} body 请求体
 * @param {object} handlers { onToken, onDone, onError }
 * @returns {() => void} 中止函数
 */
export function ssePostStream(path, body, { onToken, onDone, onError } = {}) {
  const controller = new AbortController()
  const url = `${API_PREFIX}${path}`

  const parseChunk = (raw) => {
    const lines = raw.split(/\r?\n/)
    const dataLines = []
    for (const line of lines) {
      if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).replace(/^ /, ''))
      }
    }
    return dataLines.length ? dataLines.join('\n') : null
  }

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
          const data = parseChunk(evt)
          if (data !== null && data !== '') onToken?.(data)
        }
      }
      const tail = parseChunk(buffer)
      if (tail) onToken?.(tail)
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
