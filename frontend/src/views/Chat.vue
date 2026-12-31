<template>
  <div class="chat-page" @keydown.esc="historyOpen = false">
    <aside class="session-panel page-card" :class="{ expanded: historyOpen }">
      <el-button type="primary" class="new-btn" :icon="Plus" @click="newSession(); historyOpen = false">新建会话</el-button>
      <button class="history-toggle" :aria-expanded="historyOpen" @click="historyOpen = !historyOpen">
        <el-icon><Clock /></el-icon> 历史会话 <el-icon><ArrowDown /></el-icon>
      </button>
      <div v-loading="loadingSessions" class="session-list">
        <h2>历史会话 <span>{{ sessions.length }}</span></h2>
        <div v-for="item in sessions" :key="item.id" class="session-item" :class="{ active: item.id === currentId }">
          <button class="session-name" :title="item.title" @click="openSession(item.id); historyOpen = false">
            <el-icon><ChatLineRound /></el-icon><span>{{ item.title }}</span>
          </button>
          <button class="del" :aria-label="`删除会话 ${item.title}`" @click="removeSession(item.id)"><el-icon><Delete /></el-icon></button>
        </div>
        <el-empty v-if="!loadingSessions && !sessions.length" description="暂无历史会话" :image-size="74" />
      </div>
    </aside>
    <section class="chat-panel page-card" aria-label="智能运维对话">
      <div ref="scrollRef" v-loading="opening" class="message-area" role="log" :aria-busy="streaming || opening">
        <div v-if="!messages.length" class="welcome">
          <div class="emblem">
            <svg viewBox="0 0 280 100" fill="none" aria-hidden="true">
              <g v-for="flip in [1,-1]" :key="flip" :transform="`translate(140 50) scale(${flip} 1)`">
                <path d="M30 0h86M26-12h32l15-15h25M27 12h32l15 15h17" stroke="#c3dbff" />
                <circle cx="116" r="3" fill="#93c5fd" /><circle cx="98" cy="-27" r="3" fill="#60a5fa" />
                <circle cx="91" cy="27" r="3" fill="#bcd8ff" />
              </g>
            </svg>
            <OpsMark :size="72" />
          </div>
          <h1>你好，我是 <span>OpsMind</span> 运维助手</h1>
          <p>描述设备或软件问题，我会检索企业知识库，给出排查步骤，必要时帮你转交人工处理。</p>
          <div class="examples">
            <button v-for="q in examples" :key="q.title" class="example lift" @click="useExample(q.text); focusInput()">
              <span class="example-title">
                <el-icon><component :is="q.icon" /></el-icon>{{ q.title }}
                <el-icon class="enter"><TopRight /></el-icon>
              </span>
              {{ q.text }}
            </button>
          </div>
        </div>

        <article v-for="(msg, index) in messages" :key="index" class="msg" :class="msg.role">
          <el-avatar v-if="msg.role === 'user'" :size="34" class="my-avatar">{{ state.user?.realName?.[0] || '我' }}</el-avatar>
          <OpsMark v-else :size="36" />
          <div class="bubble-wrap">
            <strong v-if="msg.role === 'assistant'" class="byline">OpsMind <span>AI</span></strong>
            <div v-if="msg.content || msg.streaming" class="bubble">
              <div class="markdown-body" v-html="render(msg.content || '思考中…')"></div>
              <span v-if="msg.streaming" class="typing" aria-label="正在生成"></span>
            </div>
            <div v-if="msg.error" class="failure" role="alert"><el-icon><Warning /></el-icon> {{ msg.error }}</div>
            <details v-if="msg.steps?.length" class="steps">
              <summary><el-icon><Connection /></el-icon> Agent 执行链 <span>{{ msg.steps.length }} 个步骤</span><el-icon><ArrowDown /></el-icon></summary>
              <div v-for="(step, s) in msg.steps" :key="step.step + s" class="step" :class="phase(step, msg)">
                <el-icon v-if="phase(step,msg) === 'failed'"><CircleCloseFilled /></el-icon>
                <el-icon v-else-if="phase(step,msg) === 'running'" class="is-loading"><Loading /></el-icon>
                <el-icon v-else><CircleCheckFilled /></el-icon>
                <b>{{ step.title }}</b>
                <span>{{ step.detail }}</span>
                <small v-if="step.costMs != null">{{ step.costMs }} ms</small>
              </div>
            </details>
            <details v-for="(tool, i) in msg.toolCalls" :key="i" class="tool" :class="phase(tool,msg)">
              <summary><el-icon><Tools /></el-icon>{{ tool.tool }}
                <span>{{ phase(tool,msg) === 'failed' ? '调用失败' : phase(tool,msg) === 'running' ? '执行中' : '已返回' }}</span>
              </summary>
              <div v-if="tool.arguments">参数：{{ tool.arguments }}</div>
              <pre v-if="tool.result || tool.error">{{ tool.result || tool.error }}</pre>
            </details>
            <details v-if="msg.references?.length" class="refs">
              <summary class="refs-title"><el-icon><Collection /></el-icon> 参考来源 · {{ msg.references.length }} 个片段<el-icon><ArrowDown /></el-icon></summary>
              <details v-for="(source, i) in msg.references" :key="`${source.docId}-${i}`" class="ref-item">
                <summary>
                  <span class="source-id">{{ i+1 }}</span> {{ source.title }}
                  <small v-if="source.score != null">融合分 {{ source.score }}</small>
                  <el-icon><ArrowDown /></el-icon>
                </summary>
                <p>{{ source.text }}</p>
              </details>
            </details>
            <div v-if="msg.role === 'assistant' && !msg.streaming && index === messages.length - 1 && msg.content" class="actions">
              <el-button type="success" plain :icon="Select" @click="markResolved">问题已解决</el-button>
              <el-button type="warning" plain :icon="Headset" :loading="transferring" @click="transfer">未解决，转人工</el-button>
              <el-button :icon="RefreshRight" @click="focusInput">继续追问</el-button>
              <span v-if="msg.mode">{{ msg.mode === 'llm' ? '大模型模式' : '离线规则模式' }}
                <template v-if="msg.costMs"> · {{ (msg.costMs / 1000).toFixed(1) }}s</template>
              </span>
            </div>
          </div>
        </article>
      </div>
      <div class="input-area">
        <el-input ref="inputRef" v-model="input" type="textarea" :autosize="{minRows:2,maxRows:5}" resize="none"
                  aria-label="输入运维问题" placeholder="描述你遇到的问题，例如：我的电脑无法连接公司内网…"
                  @keydown.enter.exact.prevent="send" />
        <div class="input-footer">
          <span><el-icon><Collection /></el-icon> 企业知识库</span>
          <small>Enter 发送，Shift + Enter 换行</small>
          <el-button type="primary" :loading="streaming" :disabled="!input.trim()" @click="send">
            <el-icon v-if="!streaming"><Promotion /></el-icon>{{ streaming ? '生成中' : '发送' }}
          </el-button>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Delete, Select, Headset, RefreshRight } from '@element-plus/icons-vue'
import MarkdownIt from 'markdown-it'
import { chatApi, streamChat } from '../api'
import OpsMark from '../components/OpsMark.vue'
import { state } from '../store/user'

const md = new MarkdownIt({ html: false, linkify: true, breaks: true })

const sessions = ref([])
const loadingSessions = ref(false)
const opening = ref(false)
const currentId = ref(null)
const messages = ref([])
const input = ref('')
const streaming = ref(false)
const transferring = ref(false)
const scrollRef = ref()
const inputRef = ref()
const historyOpen = ref(false)
const examples = [
  { title: '排查网络故障', icon: 'Connection', text: '我的电脑突然无法连接公司内网，但可以正常访问百度，昨天还能用' },
  { title: '修复打印机', icon: 'Printer', text: '楼下打印机显示脱机，重启电脑也没用' },
  { title: '查询工单进度', icon: 'Tickets', text: '帮我看看我昨天提交的工单处理完了吗' },
  { title: '安装办公软件', icon: 'Monitor', text: '新员工电脑需要安装 Office 和企业微信' }
]

function phase(event, message) {
  if (event.error || ['ERROR', 'FAIL', 'FAILED'].includes(event.status)) return 'failed'
  if (event.status === 'RUNNING') return message.error ? 'failed' : 'running'
  return 'done'
}

function render(text) {
  return md.render(text || '')
}

function useExample(text) {
  input.value = text
}

function focusInput() {
  inputRef.value?.focus()
}

async function loadSessions() {
  loadingSessions.value = !sessions.value.length
  try {
    sessions.value = await chatApi.sessions()
  } finally {
    loadingSessions.value = false
  }
}

async function openSession(id) {
  currentId.value = id
  opening.value = true
  const data = await chatApi.messages(id).finally(() => { opening.value = false })
  messages.value = data.map((item) => ({
    role: item.role,
    content: item.content,
    steps: item.steps || [],
    references: item.references || [],
    toolCalls: item.toolCalls || []
  }))
  scrollToBottom()
}

function newSession() {
  currentId.value = null
  messages.value = []
}

async function removeSession(id) {
  const confirmed = await ElMessageBox.confirm('确定删除这个会话吗？', '删除会话', {
    type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
  }).catch(() => false)
  if (!confirmed) return
  await chatApi.remove(id)
  if (currentId.value === id) {
    newSession()
  }
  await loadSessions()
}

function scrollToBottom() {
  nextTick(() => {
    if (scrollRef.value) {
      scrollRef.value.scrollTop = scrollRef.value.scrollHeight
    }
  })
}

async function send() {
  const question = input.value.trim()
  if (!question || streaming.value) return
  messages.value.push({ role: 'user', content: question })
  const answer = reactive({ role: 'assistant', content: '', steps: [], references: [], toolCalls: [], streaming: true })
  messages.value.push(answer)
  input.value = ''
  streaming.value = true
  scrollToBottom()

  try {
    await streamChat({ sessionId: currentId.value, question }, {
      session: (data) => {
        currentId.value = data.sessionId
        loadSessions()
      },
      step: (data) => {
        const index = answer.steps.findIndex((s) => s.step === data.step)
        if (index >= 0) {
          answer.steps[index] = data
        } else {
          answer.steps.push(data)
        }
        scrollToBottom()
      },
      delta: (data) => {
        answer.content += data.content
        scrollToBottom()
      },
      tool: (data) => {
        answer.toolCalls.push(data)
      },
      references: (data) => {
        answer.references = data
      },
      done: (data) => {
        if (data.content) answer.content = data.content
        answer.costMs = data.costMs
        answer.mode = data.mode
      },
      error: (data) => {
        answer.error = data.message || 'AI 服务异常'
        ElMessage.error(answer.error)
      }
    })
  } catch (e) {
    answer.error = e.message || '对话失败'
    ElMessage.error(answer.error)
  } finally {
    answer.streaming = false
    streaming.value = false
    scrollToBottom()
    loadSessions()
  }
}

async function transfer() {
  if (!currentId.value) {
    ElMessage.warning('请先进行一轮对话')
    return
  }
  transferring.value = true
  try {
    const ticket = await chatApi.transfer(currentId.value)
    ElMessage.success(`已创建工单 ${ticket.ticketNo}，处理人：${ticket.engineerName || '待分配'}`)
    await openSession(currentId.value)
  } finally {
    transferring.value = false
  }
}

async function markResolved() {
  if (!currentId.value) return
  await chatApi.resolved(currentId.value)
  ElMessage.success('感谢反馈，已记录本次 AI 自助解决')
  await openSession(currentId.value)
}

onMounted(loadSessions)
</script>

<style scoped>
.chat-page {
  display: grid; grid-template-columns: clamp(204px, 17vw, 272px) minmax(0, 1fr);
  height: 100%; min-height: 360px; gap: var(--gap);
}
.chat-page button:not(.el-button) { color: inherit; font: inherit; background: none; border: 0; }
.session-panel, .chat-panel { display: flex; flex-direction: column; min-height: 0; }
.session-panel { padding: 16px 12px; }
.new-btn { margin-inline: 3px; flex-shrink: 0; }
.session-list { overflow-y: auto; margin-top: 24px; }
.session-list h2 { display: flex; justify-content: space-between; margin: 0 8px 10px; font-size: 12px; color: var(--muted); font-weight: 500; }
.session-list :deep(.el-empty__description p) { font-size: 13px; }
.session-item, .session-name, .del, .history-toggle { display: flex; align-items: center; }
.session-item { margin-bottom: 4px; color: #465873; border-radius: 8px; font-size: 13px; transition: background .18s; }
.session-item:hover { background: var(--bg); }
.session-item.active { color: var(--primary); background: var(--soft); }
.session-name { flex: 1; min-width: 0; padding: 11px 0 11px 9px; gap: 8px; }
.session-name .el-icon { font-size: 16px; }
.session-name span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.del { padding: 10px 8px; opacity: .58; }
.chat-page .del:hover { color: var(--danger); opacity: 1; }
.history-toggle { display: none; }
.chat-panel { padding: 0; background: radial-gradient(ellipse 70% 55% at 50% 0, #edf4ff, transparent), white; }
.message-area { display: flex; flex: 1; flex-direction: column; padding: 24px 4%; overflow-y: auto; }
.welcome { width: min(100%, 690px); text-align: center; margin: auto; }
.emblem { display: grid; place-items: center; margin-bottom: 8px; }
.emblem svg { grid-area: 1 / 1; }
.emblem svg:first-child { width: 260px; max-width: 100%; }
.emblem svg:last-child { filter: drop-shadow(0 7px 12px #2563eb38); }
.welcome h1 { font-weight: 600; font-size: clamp(22px, 2vw, 30px); }
.welcome h1 span { color: var(--primary); }
.welcome p { color: var(--muted); margin: 10px auto 30px; line-height: 1.8; text-wrap: balance; }
.examples { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
.examples .example.lift {
  display: flex; flex-direction: column; align-items: stretch;
  border: 1px solid #e1eaf8; border-radius: 12px; text-align: left; padding: 16px 18px;
  background: #ffffffda; color: var(--muted); font-size: 13px; line-height: 1.65;
}
.examples .example:hover { border-color: var(--accent); }
.example-title {
  display: flex; align-items: center; gap: 10px; margin-bottom: 9px;
  color: var(--text); font-size: 15px; font-weight: 600;
}
.example-title .el-icon:first-child {
  width: 32px; height: 32px; font-size: 18px; color: var(--primary); border-radius: 9px; background: var(--soft);
}
.example:nth-child(2) .el-icon:first-child { background: #ecf9ff; color: #0783ba; }
.example:nth-child(3) .el-icon:first-child { background: #e9faf3; color: #108561; }
.example:nth-child(4) .el-icon:first-child { background: #f0f1ff; color: #5364d5; }
.enter { margin-left: auto; color: var(--subtle); }
.example:hover .enter { color: var(--primary); }
.msg { display: flex; gap: 12px; width: min(100%, 900px); margin: 0 auto 24px; overflow-wrap: anywhere; }
.msg > svg { flex: none; }
.msg.user { flex-direction: row-reverse; }
.msg:last-child { margin-bottom: 0; }
.my-avatar { background: #dce9ff; color: #2354be; }
.bubble-wrap { min-width: 0; flex: 1; }
.user .bubble-wrap { flex: initial; max-width: 82%; }
.byline { display: flex; align-items: center; gap: 8px; min-height: 34px; margin-bottom: 6px; }
.byline span { font-size: 11px; letter-spacing: .04em; background: #e5efff; color: var(--primary); border-radius: 4px; padding: 1px 5px; }
.bubble { padding: 12px 16px; border-radius: 4px 14px 14px; background: #f6f8fc; }
.user .bubble { color: white; background: var(--primary); border-radius: 14px 4px 14px 14px; }
.markdown-body { line-height: 1.85; }
.markdown-body :deep(:is(p,ul,ol,blockquote,pre,table)) { margin: .6em 0; }
.markdown-body :deep(:is(ul,ol)) { padding-left: 22px; }
.markdown-body :deep(:is(h1,h2,h3,h4,h5,h6)) { margin: 1em 0 .45em; font-size: 16px; font-weight: 600; }
.markdown-body :deep(> :first-child) { margin-top: 0; }
.markdown-body :deep(> :last-child) { margin-bottom: 0; }
.markdown-body :deep(a) { color: var(--primary); }
.user :deep(a) { color: white; }
.markdown-body :deep(blockquote) { padding-left: 12px; border-left: 3px solid var(--accent); }
.markdown-body :deep(code) { font: 13px/1.7 Consolas, monospace; background: #64748b1a; padding: 2px 4px; border-radius: 4px; }
.markdown-body :deep(pre), .tool pre { padding: 14px 16px; background: var(--nav); color: #e0edff; overflow: auto; border-radius: 9px; }
.markdown-body :deep(pre code) { background: none; padding: 0; }
.markdown-body :deep(table) { display: block; border-collapse: collapse; overflow-x: auto; }
.markdown-body :deep(:is(th,td)) { border: 1px solid #94a3b850; padding: 6px 12px; }
.markdown-body :deep(img) { max-width: 100%; }
.typing { display: block; height: 4px; width: 24px; border-radius: 4px; margin-top: 6px; background: var(--secondary); animation: pulse .85s infinite alternate; }
@keyframes pulse { to { opacity: .25; transform: scaleX(.4); } }
.steps, .tool, .refs { border: 1px solid var(--line); border-radius: 10px; background: white; font-size: 13px; padding: 0 14px; }
.steps, .tool, .refs { margin-top: 10px; }
summary, .refs-title, .failure { display: flex; align-items: center; gap: 8px; font-weight: 500; min-height: 40px; }
summary { cursor: pointer; list-style: none; }
summary:hover { color: var(--primary); }
summary .el-icon:last-child { color: var(--muted); transition: transform .18s; }
details[open] > summary .el-icon:last-child { transform: rotate(180deg); }
.steps summary span, .ref-item small, .tool summary span { font-size: 12px; margin-left: auto; white-space: nowrap; color: var(--muted); }
.steps summary .el-icon:first-child, .refs-title .el-icon:first-child { font-size: 16px; color: var(--primary); }
.refs-title .el-icon:last-child { margin-left: auto; }
.step { display: grid; grid-template-columns: auto auto 1fr auto; gap: 8px; align-items: center; color: var(--muted); padding: 5px 0; }
.step b { font-weight: 500; color: var(--text); }
.step:last-child { padding-bottom: 14px; }
.step small { font: 12px/1.4 var(--font); font-variant-numeric: tabular-nums; }
.done > .el-icon, .tool.done summary span { color: #159456; }
.running > .el-icon, .tool.running summary span { color: var(--primary); }
.failed > .el-icon, .tool.failed summary span, .failure { color: #c33131; }
.tool pre { white-space: pre-wrap; }
.refs-title { color: var(--muted); }
.refs[open] { padding-bottom: 4px; }
.ref-item { border-top: 1px solid var(--line); }
.source-id { color: var(--primary); background: var(--soft); border-radius: 4px; padding: 0 6px; font-size: 12px; }
.ref-item p { color: var(--muted); line-height: 1.8; white-space: pre-line; margin: 0 0 12px; }
.actions { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-top: 14px; }
.actions .el-button { margin: 0; font-size: 13px; padding-inline: 12px; }
.actions > span, .input-footer small { font-size: 12px; color: var(--muted); margin-left: auto; }
.input-area {
  width: min(92%, 900px); margin: 0 auto 24px; padding: 14px 16px 12px; background: white;
  border: 1px solid #c9daf7; border-radius: 16px; box-shadow: 0 5px 24px #2352a911; transition: border-color .2s, box-shadow .2s;
}
.input-area:focus-within { border-color: var(--accent); box-shadow: 0 0 0 3px #2563eb10, var(--hover-shadow); }
.input-area :deep(.el-textarea__inner) { box-shadow: none; padding: 0; font-size: 14px; line-height: 1.7; }
.input-footer, .input-footer > span { display: flex; align-items: center; }
.input-footer { gap: 12px; margin-top: 10px; }
.input-footer > span { gap: 6px; font-size: 12px; color: var(--primary); }
.input-footer .el-icon { font-size: 16px; }
.input-footer .el-button .el-icon { margin-right: 6px; }
@media (max-height: 790px) {
  .message-area { padding-block: 14px; }
  .emblem svg:first-child { width: 180px; }
  .emblem svg:last-child { height: 52px; }
  .welcome p { margin: 6px auto 16px; }
  .examples .example.lift { padding: 11px 14px; }
  .input-area { margin-bottom: 14px; }
}
@media (max-width: 850px) {
  .chat-page { grid-template-columns: minmax(0,1fr); grid-template-rows: auto minmax(0,1fr); position: relative; gap: 10px; }
  .session-panel { padding: 8px 10px; flex-direction: row-reverse; justify-content: space-between; }
  .history-toggle { display: flex; gap: 6px; }
  .session-list { display: none; }
  .expanded .session-list {
    display: block; position: absolute; inset: 54px 0 auto; max-height: 50%; z-index: 3;
    margin: 0; background: white; border: 1px solid var(--line); border-radius: 10px; padding: 12px; box-shadow: var(--hover-shadow);
  }
  .step { grid-template-columns: auto 1fr auto; gap: 4px 8px; }
  .step span { grid-row: 2; grid-column: 2/-1; }
  .input-footer small { display: none; }
  .input-footer { justify-content: space-between; }
}
@media (max-width: 560px) {
  .message-area { padding: 14px; }
  .emblem svg:first-child { width: 160px; }
  .emblem svg:last-child { height: 50px; }
  .welcome h1 { font-size: 19px; }
  .welcome p { font-size: 13px; margin: 8px auto 16px; }
  .examples { gap: 9px; }
  .examples .example.lift { padding: 10px; font-size: 12px; }
  .example-title { font-size: 13px; gap: 5px; }
  .example-title .el-icon:first-child { width: 24px; height: 24px; font-size: 16px; }
  .enter { display: none; }
  .msg { gap: 6px; }
  .msg > svg, .my-avatar { width: 26px; height: 26px; }
  .steps, .tool, .refs, .bubble { padding-inline: 10px; }
  .ref-item summary { flex-wrap: wrap; padding: 8px 0; }
  .actions .el-button { padding: 7px; font-size: 12px; }
  .input-area { padding: 10px; margin-bottom: 12px; }
}
</style>
