import axios from 'axios'
import { ElMessage } from 'element-plus'

export const TOKEN_KEY = 'opsmind-token'
export const USER_KEY = 'opsmind-user'

const request = axios.create({
  baseURL: '/api',
  timeout: 60000
})

request.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers['opsmind-token'] = token
  }
  return config
})

request.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && body.code === 200) {
      return body.data
    }
    if (body && body.code === 401) {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
      window.location.href = '/login'
      return Promise.reject(new Error(body.message))
    }
    ElMessage.error(body?.message || '请求失败')
    return Promise.reject(new Error(body?.message || '请求失败'))
  },
  (error) => {
    ElMessage.error(error.response?.data?.message || error.message || '网络异常')
    return Promise.reject(error)
  }
)

export const authApi = {
  login: (data) => request.post('/auth/login', data),
  register: (data) => request.post('/auth/register', data),
  logout: () => request.post('/auth/logout'),
  me: () => request.get('/auth/me'),
  updateProfile: (params) => request.put('/auth/profile', null, { params }),
  changePassword: (params) => request.put('/auth/password', null, { params }),
  users: (params) => request.get('/auth/users', { params }),
  engineers: () => request.get('/auth/engineers'),
  updateStatus: (id, status) => request.put(`/auth/users/${id}/status`, null, { params: { status } })
}

export const ticketApi = {
  page: (params) => request.get('/tickets', { params }),
  detail: (id) => request.get(`/tickets/${id}`),
  create: (data) => request.post('/tickets', data),
  analyze: (formData) => request.post('/tickets/analyze', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  }),
  attachmentUrl: (id) => `/api/tickets/${id}/attachment`,
  assign: (id, engineerId) => request.post(`/tickets/${id}/assign`, null, { params: { engineerId } }),
  autoAssign: (id) => request.post(`/tickets/${id}/auto-assign`),
  resolve: (data) => request.post('/tickets/resolve', data),
  close: (data) => request.post('/tickets/close', data),
  cancel: (id) => request.post(`/tickets/${id}/cancel`),
  comment: (id, content) => request.post(`/tickets/${id}/comment`, null, { params: { content } }),
  summarize: (id) => request.post(`/tickets/${id}/summarize`),
  notices: () => request.get('/tickets/notices'),
  readNotices: () => request.post('/tickets/notices/read')
}

export const chatApi = {
  sessions: () => request.get('/chat/sessions'),
  createSession: (title) => request.post('/chat/sessions', null, { params: { title } }),
  messages: (id) => request.get(`/chat/sessions/${id}/messages`),
  remove: (id) => request.delete(`/chat/sessions/${id}`),
  transfer: (id) => request.post(`/chat/sessions/${id}/transfer`),
  resolved: (id, ticketId) => request.post(`/chat/sessions/${id}/resolved`, null, { params: { ticketId } })
}

export const knowledgeApi = {
  upload: (formData) => request.post('/knowledge/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  }),
  documents: (params) => request.get('/knowledge/documents', { params }),
  detail: (id) => request.get(`/knowledge/documents/${id}`),
  remove: (id) => request.delete(`/knowledge/documents/${id}`),
  reindex: (id) => request.post(`/knowledge/documents/${id}/reindex`),
  review: (id, approved, comment) => request.post(`/knowledge/documents/${id}/review`, null,
    { params: { approved, comment } }),
  search: (q, topK) => request.get('/knowledge/search', { params: { q, topK } }),
  stats: () => request.get('/knowledge/stats')
}

export const statsApi = {
  dashboard: () => request.get('/stats/dashboard')
}

/**
 * 流式对话：使用 fetch 读取 SSE，逐段回调
 */
export async function streamChat({ sessionId, question }, handlers = {}) {
  const token = localStorage.getItem(TOKEN_KEY)
  const response = await fetch('/api/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'opsmind-token': token || ''
    },
    body: JSON.stringify({ sessionId, question })
  })
  if (!response.ok || !response.body) {
    throw new Error('AI 服务连接失败')
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const blocks = buffer.split('\n\n')
    buffer = blocks.pop() || ''
    for (const block of blocks) {
      let event = 'message'
      let data = ''
      for (const line of block.split('\n')) {
        if (line.startsWith('event:')) event = line.slice(6).trim()
        else if (line.startsWith('data:')) data += line.slice(5).trim()
      }
      if (!data) continue
      try {
        const payload = JSON.parse(data)
        handlers[event]?.(payload)
      } catch (e) {
        // 忽略无法解析的片段
      }
    }
  }
}

export default request
