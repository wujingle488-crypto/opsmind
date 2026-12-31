<template>
  <div class="page-stack tickets">
    <header>
      <div class="flex-between">
        <h1 class="page-title">工单管理</h1>
        <el-button type="primary" :icon="Plus" @click="openCreate">新建工单</el-button>
      </div>
      <p v-if="isAdmin()" class="page-desc">管理人工与 AI 提交的工单，分配运维人员并跟进处理进度。</p>
      <p v-else-if="isEngineer()" class="page-desc">查看待分配和分配给你的工单，记录处理过程与解决方案。</p>
      <p v-else class="page-desc">查看你提交的工单，跟进处理进度，确认解决后评价服务。</p>
    </header>

    <section class="metrics" aria-label="查询结果与本页统计">
      <div v-for="item in metrics" :key="item.label" class="page-card lift metric">
        <el-icon :class="['metric-icon', item.tone]"><component :is="item.icon" /></el-icon>
        <div>
          <div class="metric-label">{{ item.label }}</div>
          <strong>{{ item.value }}</strong>
        </div>
      </div>
    </section>

    <section class="page-card" aria-label="工单列表">
      <el-form class="filters" @submit.prevent="search">
        <el-input v-model="query.keyword" class="keyword" placeholder="搜索标题、编号或描述"
                  aria-label="关键词" :prefix-icon="Search" clearable />
        <el-select v-model="query.status" placeholder="全部状态" aria-label="状态" clearable>
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-select v-model="query.category" placeholder="故障类型" aria-label="故障类型" clearable>
          <el-option v-for="item in categoryOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-select v-model="query.priority" placeholder="优先级" aria-label="优先级" clearable>
          <el-option v-for="item in priorityOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-checkbox v-model="query.mine">仅看我提交的</el-checkbox>
        <div class="filter-buttons">
          <el-button type="primary" native-type="submit">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </div>
      </el-form>

      <div v-loading="loading">
        <el-table class="ticket-table" :data="rows" row-key="id" empty-text="暂无符合条件的工单">
          <el-table-column label="工单信息" min-width="208">
            <template #default="{ row }">
              <router-link :to="`/tickets/${row.id}`" class="ticket-title truncate" :title="row.title">
                <i v-if="isUnread(row.id)" class="unread-dot" aria-label="新派单"></i>{{ row.title }}
              </router-link>
              <div class="meta">
                <span>{{ row.ticketNo }}</span>
                <span v-if="row.source === 'AI'" class="ai-source"><el-icon><MagicStick /></el-icon>AI 创建</span>
                <span v-else>人工提交</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status)" class="status">{{ statusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="类型 / 优先级" width="121">
            <template #default="{ row }">
              <div>{{ categoryLabel(row.category) }}</div>
              <el-tag :type="priorityType(row.priority)" size="small">{{ priorityLabel(row.priority) }}优先级</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="报障人 / 处理人" min-width="132">
            <template #default="{ row }">
              <div class="truncate" :title="row.reporterName">{{ row.reporterName }}</div>
              <div class="secondary truncate" :title="row.engineerName">{{ row.engineerName || '待分配' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="112">
            <template #default="{ row }">
              <time :title="row.createTime">
                {{ row.createTime?.slice(0, 10) }}
                <span class="secondary">{{ row.createTime?.slice(11, 16) }}</span>
              </time>
            </template>
          </el-table-column>
          <el-table-column label="操作" :width="isAdmin() ? 138 : 76" fixed="right">
            <template #default="{ row }">
              <div class="row-actions">
                <el-button link type="primary" @click="$router.push(`/tickets/${row.id}`)">详情</el-button>
                <el-button v-if="row.status === 'PENDING' && isAdmin()" link type="primary"
                           @click="autoAssign(row)">智能派单</el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>

        <div class="compact-list">
          <article v-for="row in rows" :key="row.id" class="ticket-item">
            <div class="flex-between">
              <div class="meta">
                <span>{{ row.ticketNo }}</span>
                <span :class="{ 'ai-source': row.source === 'AI' }">{{ row.source === 'AI' ? 'AI 创建' : '人工提交' }}</span>
              </div>
              <el-tag :type="statusType(row.status)" class="status">{{ statusLabel(row.status) }}</el-tag>
            </div>
            <router-link :to="`/tickets/${row.id}`" class="ticket-title">
              <i v-if="isUnread(row.id)" class="unread-dot" aria-label="新派单"></i>{{ row.title }}
            </router-link>
            <div class="item-meta">
              {{ categoryLabel(row.category) }}
              <el-tag :type="priorityType(row.priority)" size="small">{{ priorityLabel(row.priority) }}优先级</el-tag>
            </div>
            <div class="item-meta">
              <span>报障人：{{ row.reporterName }}</span>
              <span>处理人：{{ row.engineerName || '待分配' }}</span>
            </div>
            <div class="flex-between">
              <time class="secondary">{{ row.createTime?.replace('T', ' ').slice(0, 16) }}</time>
              <div class="row-actions">
                <el-button link type="primary" @click="$router.push(`/tickets/${row.id}`)">详情</el-button>
                <el-button v-if="row.status === 'PENDING' && isAdmin()" link type="primary"
                           @click="autoAssign(row)">智能派单</el-button>
              </div>
            </div>
          </article>
          <el-empty v-if="!rows.length" :image-size="72" description="暂无符合条件的工单" />
        </div>
      </div>
      <div class="flex-between pager">
        <span>共 {{ total }} 条，本页 {{ rows.length }} 条</span>
        <el-pagination background layout="prev, pager, next" :total="total" :pager-count="5"
                       :page-size="query.size" :current-page="query.page"
                       @current-change="(page) => { query.page = page; load() }" />
      </div>
    </section>

    <el-dialog v-model="createVisible" title="新建工单" width="620px" append-to-body>
      <el-form :model="form" label-position="top" class="create-form">
        <section class="intake">
          <h3><el-icon><MagicStick /></el-icon>AI 附件识别 <span>可选</span></h3>
          <el-upload :auto-upload="false" :show-file-list="false" :disabled="analyzing"
                     accept=".pdf,.docx,.txt,.md,.log,.png,.jpg,.jpeg,.webp,.bmp"
                     :on-change="onFileChange" drag class="upload-block">
            <div class="upload-tip">
              <el-icon v-if="analyzing" class="is-loading"><Loading /></el-icon>
              <el-icon v-else><UploadFilled /></el-icon>
              {{ analyzing ? 'AI 正在识别附件内容…' : '点击或拖入故障截图、文档，自动填写工单' }}
            </div>
            <p>PDF、DOCX、TXT、MD、LOG、PNG、JPG、JPEG、WEBP、BMP · 不超过 15 MB</p>
          </el-upload>
          <div v-if="form.attachmentName" class="attached">
            <el-icon><Paperclip /></el-icon>
            <span>{{ form.attachmentName }}</span>
              <el-link type="danger" underline="never" @click="clearAttachment">移除</el-link>
          </div>
          <p v-if="draftHint" class="draft-hint" role="status">{{ draftHint }}</p>
        </section>
        <el-form-item label="工单标题" required>
          <el-input v-model="form.title" placeholder="简明描述故障，例如：三楼打印机无法打印" />
        </el-form-item>
        <div class="classification">
          <el-form-item label="故障类型">
            <el-select v-model="form.category" placeholder="自动识别" clearable>
              <el-option v-for="item in categoryOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="优先级">
            <el-select v-model="form.priority" placeholder="自动识别" clearable>
              <el-option v-for="item in priorityOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="故障描述">
          <el-input v-model="form.description" type="textarea" :rows="4"
                    placeholder="请描述故障现象、影响范围及已尝试的操作" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :disabled="analyzing" @click="submitCreate">提交工单</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="noticeVisible" title="你有新的派单" width="520px" append-to-body>
      <p class="page-desc">以下工单已分配给你，请尽快处理。</p>
      <ul class="notice-list">
        <li v-for="item in noticeState.items" :key="item.id">
          <router-link :to="`/tickets/${item.ticketId}`" @click="ackNotices">
            <strong>{{ item.title }}</strong>
            <span>{{ item.ticketNo }} · {{ item.priority === 'HIGH' ? '高优先级' : '待处理' }}</span>
          </router-link>
        </li>
      </ul>
      <template #footer>
        <el-button type="primary" @click="ackNotices">我知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Search, Refresh } from '@element-plus/icons-vue'
import { ticketApi } from '../api'
import { isAdmin, isEngineer } from '../store/user'
import { noticeState, refreshNotices, markNoticesRead } from '../store/notice'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const createVisible = ref(false)
const analyzing = ref(false)
const draftHint = ref('')
const noticeVisible = ref(false)
const unreadIds = computed(() => new Set(noticeState.items.map((item) => item.ticketId)))
const isUnread = (id) => unreadIds.value.has(id)

async function ackNotices() {
  noticeVisible.value = false
  await markNoticesRead()
}

watch(() => noticeState.count, (count) => {
  if (isEngineer() && count > 0) noticeVisible.value = true
})

const metrics = computed(() => [
  { label: '查询结果总数', value: total.value, icon: 'List', tone: 'total' },
  { label: '本页待受理', value: rows.value.filter(row => row.status === 'PENDING').length, icon: 'Clock', tone: 'pending' },
  { label: '本页处理中', value: rows.value.filter(row => row.status === 'ASSIGNED').length, icon: 'Tools', tone: 'assigned' },
  { label: '本页高优先级', value: rows.value.filter(row => row.priority === 'HIGH').length, icon: 'Flag', tone: 'urgent' }
])

const query = reactive({ page: 1, size: 10, status: '', category: '', priority: '', keyword: '', mine: false })
const form = reactive({
  title: '', description: '', category: '', priority: '',
  aiSummary: '', attachmentName: '', attachmentPath: '', attachmentType: ''
})

const statusOptions = [
  { label: '待受理', value: 'PENDING' },
  { label: '处理中', value: 'ASSIGNED' },
  { label: '已解决', value: 'RESOLVED' },
  { label: '已关闭', value: 'CLOSED' },
  { label: '已取消', value: 'CANCELED' }
]

const categoryOptions = [
  { label: '网络故障', value: 'NETWORK' },
  { label: '打印机故障', value: 'PRINTER' },
  { label: '软件故障', value: 'SOFTWARE' },
  { label: '账号权限', value: 'ACCOUNT' },
  { label: '硬件故障', value: 'HARDWARE' },
  { label: '其他问题', value: 'OTHER' }
]

const priorityOptions = [
  { label: '高', value: 'HIGH' },
  { label: '中', value: 'MEDIUM' },
  { label: '低', value: 'LOW' }
]

const statusLabel = (v) => statusOptions.find((i) => i.value === v)?.label || v
const categoryLabel = (v) => categoryOptions.find((i) => i.value === v)?.label || v
const priorityLabel = (v) => priorityOptions.find((i) => i.value === v)?.label || v
const priorityType = (v) => ({ HIGH: 'danger', MEDIUM: 'warning', LOW: 'info' }[v] || 'info')
const statusType = (v) => ({ PENDING: 'warning', ASSIGNED: 'primary', RESOLVED: 'success', CLOSED: 'info', CANCELED: 'info' }[v] || 'info')

async function load() {
  loading.value = true
  try {
    const data = await ticketApi.page({ ...query })
    rows.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function search() {
  query.page = 1
  load()
}

function reset() {
  Object.assign(query, { page: 1, status: '', category: '', priority: '', keyword: '', mine: false })
  load()
}

function openCreate() {
  Object.assign(form, {
    title: '', description: '', category: '', priority: '',
    aiSummary: '', attachmentName: '', attachmentPath: '', attachmentType: ''
  })
  draftHint.value = ''
  createVisible.value = true
}

/** 上传附件后调用后端识别，自动回填工单字段 */
async function onFileChange(uploadFile) {
  const raw = uploadFile?.raw
  if (!raw) return
  analyzing.value = true
  draftHint.value = ''
  try {
    const fd = new FormData()
    fd.append('file', raw)
    const draft = await ticketApi.analyze(fd)
    form.title = draft.title || form.title
    form.category = draft.category || ''
    form.priority = draft.priority || ''
    form.description = draft.description || ''
    form.aiSummary = draft.summary || ''
    form.attachmentName = draft.attachmentName || raw.name
    form.attachmentPath = draft.attachmentPath || ''
    form.attachmentType = draft.attachmentType || ''
    draftHint.value = draft.hint || (draft.mode === 'llm'
      ? 'AI 已从附件中识别故障类型与描述，请核对后提交'
      : '已按关键词规则识别，请核对后提交')
  } finally {
    analyzing.value = false
  }
}

function clearAttachment() {
  form.attachmentName = ''
  form.attachmentPath = ''
  form.attachmentType = ''
  draftHint.value = ''
}

async function submitCreate() {
  if (!form.title.trim()) {
    ElMessage.warning('请填写工单标题')
    return
  }
  await ticketApi.create({ ...form })
  ElMessage.success('工单创建成功')
  createVisible.value = false
  load()
}

async function autoAssign(row) {
  const ticket = await ticketApi.autoAssign(row.id)
  ElMessage.success(`已派单给 ${ticket.engineerName}`)
  load()
}

onMounted(async () => {
  load()
  if (!isEngineer()) return
  await refreshNotices()
  if (noticeState.count) noticeVisible.value = true
})
</script>

<style scoped>
.tickets { container: tickets / inline-size; }
.metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--gap);
}
.metric { display: flex; align-items: center; gap: 14px; padding-block: 16px; }
.metric-icon {
  width: 44px;
  height: 44px;
  flex: none;
  border-radius: 12px;
  font-size: 21px;
  color: var(--primary);
  background: var(--soft);
}
.pending { color: #bd710c; background: #fff5df; }
.assigned { color: #087eb5; background: #e8f7ff; }
.urgent { color: #d54747; background: #ffeded; }
.metric-label, .pager, .item-meta { font-size: 13px; color: var(--muted); }
.metric strong { display: block; font-size: 28px; line-height: 1.25; font-weight: 600; font-variant-numeric: tabular-nums; }

.filters {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 120px 132px 108px auto auto;
  gap: 12px;
  align-items: center;
  margin-bottom: var(--gap);
}
.filters .el-checkbox { margin: 0; }
.filter-buttons, .row-actions { display: flex; gap: 10px; }
.filter-buttons .el-button, .row-actions .el-button { margin: 0; }
.truncate { overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.ticket-title { display: block; color: var(--text); font-weight: 600; text-decoration: none; }
.unread-dot {
  display: inline-block; width: 8px; height: 8px; margin-right: 6px; border-radius: 50%;
  background: #ef4444; vertical-align: middle;
}
.notice-list { list-style: none; margin: 12px 0 0; padding: 0; display: grid; gap: 10px; }
.notice-list a {
  display: grid; gap: 4px; padding: 12px 14px; border: 1px solid var(--line); border-radius: 10px;
  text-decoration: none; color: var(--text); background: #fff7f7;
}
.notice-list span { color: var(--muted); font-size: 12px; }
.ticket-title:hover { color: var(--primary); }
.secondary, .meta {
  display: block;
  color: var(--muted);
  font-size: 12px;
  margin-top: 4px;
  font-variant-numeric: tabular-nums;
}
.meta, .ai-source, .item-meta { display: flex; align-items: center; gap: 9px; flex-wrap: wrap; }
.meta > span + span { border-left: 1px solid var(--el-border-color); line-height: 1; padding-left: 9px; }
.ai-source { color: var(--primary); gap: 3px; }
.status :deep(.el-tag__content) { display: inline-flex; gap: 5px; align-items: center; }
.status :deep(.el-tag__content)::before { content: ''; width: 6px; height: 6px; border-radius: 50%; background: currentColor; }
.pager { margin-top: var(--gap); }
.compact-list { display: none; }

.intake { margin-bottom: 18px; overflow-wrap: anywhere; }
.intake h3, .upload-tip, .attached { display: flex; align-items: center; gap: 8px; }
.intake h3 { font-size: 14px; color: var(--text); font-weight: 500; margin-bottom: 8px; }
.intake h3 .el-icon, .upload-tip { color: var(--primary); }
.intake h3 span, .upload-block p { font-weight: 400; color: var(--muted); font-size: 12px; }
.upload-block :deep(.el-upload-dragger) { padding: 16px 10px; }
.upload-tip { justify-content: center; margin-bottom: 6px; font-weight: 500; }
.upload-tip .el-icon { font-size: 22px; }
.attached { margin-top: 10px; font-size: 13px; }
.attached span { flex: 1; min-width: 0; }
.draft-hint { margin-top: 6px; color: #137846; font-size: 13px; }
.classification { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
.create-form .el-form-item { margin-bottom: 16px; }

@container tickets (max-width: 940px) {
  .filters { grid-template-columns: minmax(0, 1fr) 120px 136px 112px; }
  .filter-buttons { grid-column: 2 / -1; justify-content: flex-end; }
  .metric { gap: 10px; padding-inline: 14px; }
}
@container tickets (max-width: 860px) {
  .ticket-table { display: none; }
  .compact-list { display: block; }
  .ticket-item {
    display: grid;
    gap: 8px;
    border-block-start: 1px solid var(--line);
    padding-block: 15px;
    overflow-wrap: anywhere;
  }
  .ticket-item:last-child { border-bottom: 1px solid var(--line); }
  .ticket-item .meta, .ticket-item .secondary { margin: 0; }
  .item-meta { gap: 4px 12px; }
}
@container tickets (max-width: 720px) {
  .metrics, .filters { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
  .metric { padding: 12px; }
  .metric-icon { width: 34px; height: 34px; font-size: 17px; border-radius: 9px; }
  .metric-label { font-size: 12px; }
  .metric strong { font-size: 21px; }
  .keyword, .filter-buttons { grid-column: 1 / -1; }
  .filter-buttons .el-button { flex: 1; }
  .pager { justify-content: center; }
}
</style>
