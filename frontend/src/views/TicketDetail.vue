<template>
  <div v-if="detail" class="page-stack detail">
    <header class="detail-header">
      <div>
        <h1 class="page-title">{{ ticket.title }}</h1>
        <div class="page-desc identifiers">
          <span>{{ ticket.ticketNo }}</span>
          <span>{{ detail.categoryLabel }}</span>
          <el-tag :type="priorityType(ticket.priority)" size="small">{{ detail.priorityLabel }}优先级</el-tag>
        </div>
      </div>
      <el-button :icon="Back" @click="$router.push('/tickets')">返回列表</el-button>
    </header>

    <section class="page-card workflow" aria-label="工单状态和操作">
      <div class="status-line">
        <el-tag :type="statusType(ticket.status)" size="large" class="status">{{ detail.statusLabel }}</el-tag>
        <p>{{ statusHint }}</p>
      </div>
      <div v-if="isAdmin() || isEngineer() || canClose" class="actions">
        <template v-if="isAdmin() && ticket.status === 'PENDING'">
          <el-button type="primary" @click="autoAssign"><el-icon><MagicStick /></el-icon>智能派单</el-button>
          <el-button @click="manualAssign"><el-icon><User /></el-icon>人工派单</el-button>
        </template>
        <el-button v-if="canResolve" type="primary" @click="resolveVisible = true">
          <el-icon><EditPen /></el-icon>提交解决方案
        </el-button>
        <el-button v-if="canClose" type="primary" @click="closeVisible = true">
          <el-icon><CircleCheck /></el-icon>
          确认解决并评价
        </el-button>
        <el-button v-if="isEngineer() || isAdmin()" type="primary" plain :loading="summarizing" @click="summarize">
          <el-icon v-if="!summarizing"><Reading /></el-icon>AI 沉淀知识
        </el-button>
      </div>
    </section>

    <div class="detail-columns">
      <div class="page-stack">
        <section class="page-card">
          <h2 class="card-title"><el-icon><Document /></el-icon>工单信息</h2>
          <dl class="facts">
            <div><dt>报障人</dt><dd>{{ ticket.reporterName }}</dd></div>
            <div><dt>处理部门</dt><dd>{{ ticket.dept || '—' }}</dd></div>
            <div><dt>处理人</dt><dd>{{ ticket.engineerName || '待分配' }}</dd></div>
            <div><dt>来源</dt><dd>{{ ticket.source === 'AI' ? 'AI 助手创建' : '人工提交' }}</dd></div>
            <div><dt>创建时间</dt><dd>{{ fmt(ticket.createTime) }}</dd></div>
            <div><dt>解决时间</dt><dd>{{ fmt(ticket.finishTime) || '—' }}</dd></div>
          </dl>
          <h3 class="subheading">故障描述</h3>
          <p class="prose">{{ ticket.description || '未填写故障描述' }}</p>

          <div v-if="ticket.attachmentName" class="attachment">
            <h3 class="subheading">用户附件</h3>
            <div class="attachment-body">
              <el-image v-if="ticket.attachmentType === 'IMAGE'" :src="attachmentUrl" :preview-src-list="[attachmentUrl]"
                        fit="contain" class="attach-img" :alt="ticket.attachmentName" preview-teleported />
              <div>
                <a :href="attachmentUrl" target="_blank" rel="noopener" class="attach-link">
                  <el-icon><Paperclip /></el-icon>{{ ticket.attachmentName }}
                </a>
                <p class="page-desc">{{ ticket.attachmentType === 'IMAGE' ? '点击截图放大预览' : '点击文件名查看附件' }}</p>
              </div>
            </div>
          </div>
        </section>

        <section v-if="ticket.solution || ticket.score" class="page-card">
          <div v-if="ticket.solution">
            <h2 class="card-title"><el-icon class="resolved"><CircleCheck /></el-icon>解决方案</h2>
            <p class="prose">{{ ticket.solution }}</p>
          </div>
          <div v-if="ticket.score" class="feedback">
            <div class="rating">
              <h3 class="subheading">满意度</h3>
              <el-rate :model-value="ticket.score" disabled />
              <span>{{ ticket.score }} 分</span>
            </div>
            <p v-if="ticket.remark" class="prose">{{ ticket.remark }}</p>
          </div>
        </section>

        <section v-if="ticket.aiSolution" class="page-card ai-advice">
          <h2 class="card-title"><el-icon><MagicStick /></el-icon>AI 建议方案</h2>
          <p class="prose">{{ ticket.aiSolution }}</p>
        </section>
      </div>

      <aside class="page-card">
        <div class="flex-between">
          <h2 class="card-title"><el-icon><Clock /></el-icon>处理记录</h2>
          <span class="count">{{ detail.records.length }} 条</span>
        </div>
        <el-timeline v-if="detail.records.length" class="timeline">
          <el-timeline-item v-for="record in detail.records" :key="record.id"
                            :timestamp="fmt(record.createTime)" placement="top"
                            :type="recordType(record.action)">
            <div class="record-title">
              {{ actionLabel(record.action) }}
              <span>{{ record.operatorName }}</span>
            </div>
            <p class="record-content">{{ record.content }}</p>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else :image-size="68" description="暂无处理记录" />
      </aside>
    </div>

    <el-dialog v-model="resolveVisible" title="提交解决方案" width="540px" append-to-body>
      <div class="dialog-context">
        <strong>{{ ticket.title }}</strong>
        <p>提交后，工单将标记为已解决，等待确认与评价。</p>
      </div>
      <el-form label-position="top">
        <el-form-item label="解决方案" required>
          <el-input v-model="solution" type="textarea" :rows="6" placeholder="请填写故障原因、实际处理过程和验证结果" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resolveVisible = false">取消</el-button>
        <el-button type="primary" @click="submitResolve">提交解决方案</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="closeVisible" title="确认解决并评价" width="500px" append-to-body>
      <div class="dialog-context">
        <strong>{{ ticket.title }}</strong>
        <p>请确认故障已解决，提交评价后将关闭工单。</p>
      </div>
      <el-form label-position="top">
        <el-form-item label="服务评分">
          <div class="rating">
            <el-rate v-model="score" size="large" />
            <span>{{ score }} 分</span>
          </div>
        </el-form-item>
        <el-form-item label="服务评价">
          <el-input v-model="remark" type="textarea" :rows="4" placeholder="可以说说处理效果、响应速度或改进建议" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="closeVisible = false">取消</el-button>
        <el-button type="primary" @click="submitClose">提交评价并关闭</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="assignVisible" title="人工派单" width="500px" append-to-body>
      <div class="dialog-context">
        <strong>{{ ticket.title }}</strong>
        <p>{{ detail.categoryLabel }} · {{ detail.priorityLabel }}优先级 · 处理部门：{{ ticket.dept || '—' }}</p>
      </div>
      <el-form label-position="top">
        <el-form-item label="运维人员" required>
          <el-select v-model="engineerId" placeholder="请选择运维人员" fit-input-width no-data-text="暂无可选运维人员">
            <el-option v-for="item in engineers" :key="item.id" :value="item.id"
                       :label="`${item.realName}（${item.dept}｜${item.skills || '通用'}）`" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :disabled="engineerId == null" @click="submitAssign">确认派单</el-button>
      </template>
    </el-dialog>
  </div>
  <section v-else class="page-card" aria-live="polite">
    <el-skeleton v-if="loading" animated :rows="5" aria-label="正在加载工单" />
    <el-empty v-else description="未能加载工单详情">
      <el-button @click="$router.push('/tickets')">返回列表</el-button>
      <el-button type="primary" @click="load">重新加载</el-button>
    </el-empty>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Back } from '@element-plus/icons-vue'
import { authApi, ticketApi } from '../api'
import { isAdmin, isEngineer, state } from '../store/user'

const route = useRoute()
const detail = ref(null)
const loading = ref(true)
const ticket = computed(() => detail.value?.ticket)
const attachmentUrl = computed(() => ticketApi.attachmentUrl(route.params.id))

/** 统一时间显示：2026-12-28T10:47:09.437 → 2026-12-28 10:47 */
function fmt(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}
const resolveVisible = ref(false)
const closeVisible = ref(false)
const assignVisible = ref(false)
const solution = ref('')
const score = ref(5)
const remark = ref('')
const engineerId = ref(null)
const engineers = ref([])
const summarizing = ref(false)

const canResolve = computed(() =>
  detail.value && detail.value.ticket.status === 'ASSIGNED' && (isEngineer() || isAdmin()))

const canClose = computed(() =>
  detail.value && ticket.value.status === 'RESOLVED' && ticket.value.reporterId === state.user?.id)

const statusHint = computed(() => ({
  PENDING: isAdmin() ? '请选择智能派单或手动指定运维人员。' : '等待管理员分配运维人员。',
  ASSIGNED: canResolve.value ? '处理完成后，请提交实际解决方案。' : '运维人员正在处理，请留意处理记录。',
  RESOLVED: canClose.value ? '请核对解决方案，确认问题已解决后评价服务。' : '解决方案已提交，等待报障人确认并评价。',
  CLOSED: '处理已结束，可查看解决方案与处理记录。',
  CANCELED: '工单已取消，处理流程已结束。'
}[ticket.value.status]))

const priorityType = (v) => ({ HIGH: 'danger', MEDIUM: 'warning', LOW: 'info' }[v] || 'info')
const statusType = (v) => ({ PENDING: 'warning', ASSIGNED: 'primary', RESOLVED: 'success', CLOSED: 'info', CANCELED: 'info' }[v] || 'info')
const recordType = (action) => ({ CREATE: 'primary', ASSIGN: 'primary', RESOLVE: 'success', AI_RESOLVE: 'success' }[action] || 'info')

const actionLabels = {
  CREATE: '创建工单',
  ASSIGN: '派单',
  RESOLVE: '提交解决方案',
  CLOSE: '关闭工单',
  CANCEL: '取消工单',
  COMMENT: '沟通记录',
  AI_RESOLVE: 'AI 自助解决'
}

const actionLabel = (action) => actionLabels[action] || action

async function load() {
  loading.value = true
  try {
    detail.value = await ticketApi.detail(route.params.id)
  } catch {
    // 请求拦截器显示服务端错误；保留已加载的详情供用户查看。
  } finally {
    loading.value = false
  }
}

async function autoAssign() {
  const ticket = await ticketApi.autoAssign(detail.value.ticket.id)
  ElMessage.success(`已派单给 ${ticket.engineerName}`)
  load()
}

async function manualAssign() {
  engineers.value = await authApi.engineers()
  assignVisible.value = true
}

async function submitAssign() {
  await ticketApi.assign(detail.value.ticket.id, engineerId.value)
  ElMessage.success('派单成功')
  assignVisible.value = false
  load()
}

async function submitResolve() {
  if (!solution.value.trim()) {
    ElMessage.warning('请填写解决方案')
    return
  }
  await ticketApi.resolve({ ticketId: detail.value.ticket.id, solution: solution.value })
  ElMessage.success('已标记为已解决')
  resolveVisible.value = false
  load()
}

async function submitClose() {
  await ticketApi.close({ ticketId: detail.value.ticket.id, score: score.value, remark: remark.value })
  ElMessage.success('工单已关闭')
  closeVisible.value = false
  load()
}

async function summarize() {
  summarizing.value = true
  try {
    const doc = await ticketApi.summarize(detail.value.ticket.id)
    ElMessage.success(`已生成知识草稿：${doc.title}，等待管理员审核`)
  } finally {
    summarizing.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.detail { container: ticket-detail / inline-size; overflow-wrap: anywhere; }
.detail-header, .detail-columns {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: var(--gap);
  align-items: start;
}
.detail-header .el-button { align-self: center; }
.identifiers, .workflow, .actions, .status-line, .card-title, .rating, .record-title {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.identifiers { font-variant-numeric: tabular-nums; }
.identifiers > span:first-child { border-right: 1px solid var(--el-border-color); padding-right: 10px; line-height: 1; }
.workflow { justify-content: space-between; gap: 14px; padding-block: 16px; }
.status-line { color: var(--muted); font-size: 13px; flex-wrap: nowrap; }
.status { flex-shrink: 0; font-size: 14px; }
.status :deep(.el-tag__content) { display: inline-flex; align-items: center; gap: 6px; }
.status :deep(.el-tag__content)::before { content: ''; width: 7px; height: 7px; background: currentColor; border-radius: 50%; }
.actions .el-button { margin: 0; }
.actions .el-icon { margin-right: 6px; }

.detail-columns { grid-template-columns: minmax(0, 1.9fr) minmax(286px, 1fr); }
.card-title { gap: 8px; }
.card-title .el-icon { color: var(--primary); font-size: 18px; }
.card-title .resolved { color: #138047; }
.facts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  margin: 18px 0;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--line);
}
.facts dt, .count { color: var(--muted); font-size: 13px; }
.facts dd { margin: 4px 0 0; color: var(--text); font-variant-numeric: tabular-nums; }
.subheading, .record-title { font-size: 14px; font-weight: 600; }
.prose, .record-content {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  margin-top: 10px;
  line-height: 1.8;
  color: var(--el-text-color-regular);
}
.attachment { margin-top: 18px; }
.attachment-body {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
  background: var(--bg);
  margin-top: 10px;
  padding: 12px;
  border-radius: 10px;
}
.attachment-body > div:last-child { flex: 1 1 160px; min-width: 0; }
.attach-img {
  width: 188px;
  max-width: 100%;
  height: 116px;
  border-radius: 8px;
  border: 1px solid var(--line);
  background: var(--surface);
}
.attach-link { color: var(--primary); text-decoration: none; }
.attach-link:hover { text-decoration: underline; }
.attach-link .el-icon { margin-right: 6px; vertical-align: middle; }
.ai-advice { background: linear-gradient(135deg, #f5f9ff, var(--surface)); border-color: var(--el-color-primary-light-8); }
.feedback:not(:first-child) { margin-top: 16px; padding-top: 16px; border-top: 1px solid var(--line); }
.rating span { color: #a35a04; font-weight: 600; }

.timeline { margin: 22px 0 0; padding-left: 3px; }
.timeline :deep(.el-timeline-item) { padding-bottom: 24px; }
.timeline :deep(.el-timeline-item:last-child) { padding-bottom: 0; }
.timeline :deep(.el-timeline-item__tail) { border-left: 1px solid var(--el-border-color); }
.timeline :deep(.el-timeline-item__node) { box-shadow: 0 0 0 4px var(--bg); }
.timeline :deep(.el-timeline-item__timestamp) { color: var(--muted); font-variant-numeric: tabular-nums; }
.record-title { gap: 4px 10px; }
.record-title span { font-size: 12px; font-weight: 400; color: var(--muted); }
.record-content { margin-top: 5px; font-size: 13px; }
.dialog-context {
  padding: 12px 14px;
  margin-bottom: 18px;
  color: var(--text);
  background: var(--soft);
  border-radius: 9px;
  overflow-wrap: anywhere;
}
.dialog-context strong { font-weight: 600; }
.dialog-context p { margin-top: 5px; font-size: 13px; color: var(--muted); }

@container ticket-detail (max-width: 810px) {
  .detail-columns { grid-template-columns: minmax(0, 1fr); }
}
@container ticket-detail (max-width: 570px) {
  .detail-header { grid-template-columns: minmax(0, 1fr); gap: 10px; }
  .detail-header .el-button { grid-row: 1; justify-self: start; }
  .facts { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px 10px; }
  .facts dd { font-size: 13px; }
  .actions { width: 100%; gap: 8px; }
  .actions .el-button { flex: 1 0 auto; padding-inline: 10px; }
  .attach-img { width: 100%; height: 154px; }
}
</style>
