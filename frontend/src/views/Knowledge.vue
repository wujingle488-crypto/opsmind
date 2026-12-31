<template>
  <div class="knowledge page-stack">
    <header class="flex-between">
      <div>
        <h1 class="page-title">知识库</h1>
        <p class="page-desc">管理运维文档与 AI 沉淀的解决方案，验证知识检索效果。</p>
      </div>
      <el-button type="primary" :icon="Upload" @click="uploadVisible = true">上传知识文档</el-button>
    </header>

    <section class="metrics" aria-label="知识库概览">
      <div v-for="metric in metrics" :key="metric.key" class="page-card lift metric">
        <el-icon class="tile" :class="metric.tone"><component :is="metric.icon" /></el-icon>
        <div>
          <div class="secondary">{{ metric.label }}</div>
          <strong>{{ stats[metric.key]?.toLocaleString('zh-CN') ?? '—' }}</strong>
        </div>
      </div>
    </section>

    <section class="page-card workspace">
      <div class="engine secondary">
        <el-icon><Cpu /></el-icon>向量模型
        <span :title="stats.embeddingModel">{{ stats.embeddingModel || '—' }}</span>
        <el-icon><Collection /></el-icon>向量库
        <span :title="stats.vectorStore">{{ stats.vectorStore || '—' }}</span>
      </div>
      <el-tabs v-model="activeTab">
        <el-tab-pane name="documents">
          <template #label><span class="tab-label card-title"><el-icon><Files /></el-icon>文档管理</span></template>
          <el-form class="filters" @submit.prevent="filterDocuments">
            <el-input v-model="query.keyword" :prefix-icon="Search" aria-label="知识标题" placeholder="搜索知识标题" clearable />
            <el-select v-model="query.kind" aria-label="文档类型" placeholder="全部类型" clearable>
              <el-option label="上传文档" value="FILE" />
              <el-option label="AI 沉淀" value="DIGEST" />
            </el-select>
            <el-select v-model="query.status" aria-label="文档状态" placeholder="全部状态" clearable>
              <el-option v-for="(label, value) in statusLabels" :key="value" :label="label" :value="value" />
            </el-select>
            <el-button type="primary" native-type="submit">查询</el-button>
          </el-form>

          <div v-loading="loading" class="documents">
            <table aria-label="知识文档">
              <thead>
                <tr>
                  <th>知识标题 / 分类</th>
                  <th class="count">检索子块</th>
                  <th class="status">状态</th>
                  <th class="owner">上传人 / 创建时间</th>
                  <th class="actions">操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="row in rows" :key="row.id">
                  <td class="identity">
                    <div class="doc">
                      <el-icon class="tile" :class="fileIcon(row).tone">
                        <component :is="fileIcon(row).icon" />
                      </el-icon>
                      <div class="doc-info">
                        <button class="doc-link" :title="row.title" @click="showDetail(row)">{{ row.title }}</button>
                        <div class="secondary">{{ typeLabel(row) }} <span class="sep">·</span> {{ categoryLabel(row.category) }}</div>
                      </div>
                    </div>
                  </td>
                  <td class="count">{{ row.chunkCount ?? '—' }}<span class="mobile-only"> 个子块</span></td>
                  <td class="status">
                    <el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
                  </td>
                  <td class="owner">
                    <div>{{ row.uploaderName || '—' }}</div>
                    <time class="secondary" :datetime="row.createTime" :title="row.createTime">{{ row.createTime?.replace('T', ' ').slice(0, 16) || '—' }}</time>
                  </td>
                  <td class="actions">
                    <div class="action-list">
                      <el-button link type="primary" @click="showDetail(row)">查看</el-button>
                      <template v-if="row.kind === 'DIGEST' && row.status === 'REVIEWING'">
                        <el-button link type="success" @click="review(row, true)">通过</el-button>
                        <el-button link type="danger" @click="review(row, false)">驳回</el-button>
                        <el-dropdown trigger="click" placement="bottom-end">
                          <el-button link aria-label="更多操作"><el-icon><MoreFilled /></el-icon></el-button>
                          <template #dropdown>
                            <el-dropdown-menu>
                              <el-dropdown-item @click="reindex(row)">重建索引</el-dropdown-item>
                              <el-dropdown-item divided @click="remove(row)"><span class="danger">删除</span></el-dropdown-item>
                            </el-dropdown-menu>
                          </template>
                        </el-dropdown>
                      </template>
                      <template v-else>
                        <el-button link @click="reindex(row)">重建索引</el-button>
                        <el-button link type="danger" @click="remove(row)">删除</el-button>
                      </template>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
            <el-empty v-if="!loading && !rows.length" :image-size="78" description="暂无符合条件的文档" />
          </div>
          <el-pagination class="pager" background layout="total, prev, pager, next" :total="total"
                         :pager-count="5" :page-size="query.size" :current-page="query.page"
                         @current-change="(page) => { query.page = page; load() }" />
        </el-tab-pane>

        <el-tab-pane name="retrieval">
          <template #label><span class="tab-label card-title"><el-icon><Search /></el-icon>检索测试</span></template>
          <div class="search-panel">
            <div class="flow">
              <span>向量</span><span>关键词</span><span>标题 / 章节</span>
              <el-icon><Right /></el-icon><strong>RRF 融合</strong>
            </div>
            <p class="page-desc">从已上线文档中三路召回，按融合分返回最多 {{ topK }} 个父块。</p>
            <div class="search-bar">
              <el-input v-model="searchText" aria-label="检索问题" placeholder="例如：VPN 频繁掉线怎么处理" clearable @keyup.enter="doSearch" />
              <el-button type="primary" :icon="Search" :loading="searching" @click="doSearch">检索</el-button>
            </div>
          </div>
          <section v-loading="searching" class="results" aria-live="polite">
            <template v-if="results.length">
              <h2 class="card-title">召回结果 <span class="secondary">{{ results.length }} 个父块</span></h2>
              <article v-for="(item, index) in results" :key="item.parentId ?? index" class="result">
                <div class="flex-between">
                  <h3><span class="rank">{{ index + 1 }}</span>{{ item.title }}</h3>
                  <span class="score" :title="String(item.score)">RRF 融合分 <strong>{{ item.score?.toFixed(6) ?? '—' }}</strong></span>
                </div>
                <div class="result-meta secondary">
                  <span>章节：{{ item.section || '正文' }}</span>
                  <span>召回通道</span>
                  <el-tag v-for="channel in item.channel?.split('+')" :key="channel" size="small">{{ channel }}</el-tag>
                  <span v-if="!item.channel">—</span>
                </div>
                <p class="body-text">{{ item.text }}</p>
              </article>
            </template>
            <el-empty v-else-if="!searching" :image-size="78" :description="searched ? '没有召回相关片段，请调整问题后重试' : '输入问题并检索，查看命中的章节和父块内容'" />
          </section>
        </el-tab-pane>
      </el-tabs>
    </section>

    <el-dialog v-model="uploadVisible" title="上传知识文档" width="520px">
      <el-form label-position="top">
        <el-form-item label="文档文件" required>
          <el-upload class="uploader" drag :auto-upload="false" :limit="1" :on-change="onFileChange"
                     :on-remove="onFileRemove" :file-list="fileList">
            <el-icon class="upload-icon"><UploadFilled /></el-icon>
            <div>拖放文件到此处，或 <strong>点击选择</strong></div>
            <div class="secondary">PDF、Word（.docx）、Markdown 或 TXT，一次 1 个文件</div>
          </el-upload>
        </el-form-item>
        <el-form-item label="知识标题">
          <el-input v-model="uploadForm.title" placeholder="不填则使用文件名" />
        </el-form-item>
        <el-form-item label="知识分类">
          <el-select v-model="uploadForm.category" placeholder="选择分类">
            <el-option v-for="item in categoryOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <p class="page-desc upload-tip">上传后自动解析正文、划分父子块并生成检索向量。</p>
      </el-form>
      <template #footer>
        <el-button @click="uploadVisible = false">取消</el-button>
        <el-button type="primary" :loading="uploading" @click="submitUpload">开始上传并向量化</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="drawerVisible" title="文档详情" size="min(680px, 100vw)">
      <div v-if="detailDoc" class="drawer-body">
        <div class="doc">
          <el-icon class="tile" :class="fileIcon(detailDoc.document).tone">
            <component :is="fileIcon(detailDoc.document).icon" />
          </el-icon>
          <h2 class="card-title">{{ detailDoc.document.title }}</h2>
          <el-tag size="small" :type="statusType(detailDoc.document.status)">{{ statusLabel(detailDoc.document.status) }}</el-tag>
        </div>
        <dl class="doc-meta">
          <div><dt>文档类型</dt><dd>{{ typeLabel(detailDoc.document) }}</dd></div>
          <div><dt>知识分类</dt><dd>{{ categoryLabel(detailDoc.document.category) }}</dd></div>
          <div><dt>上传人</dt><dd>{{ detailDoc.document.uploaderName || '—' }}</dd></div>
          <div><dt>检索子块</dt><dd>{{ detailDoc.document.chunkCount ?? '—' }}</dd></div>
        </dl>
        <p v-if="detailDoc.document.reviewComment" class="secondary">审核意见：{{ detailDoc.document.reviewComment }}</p>
        <section v-if="detailDoc.chunks.length" class="chunks">
          <div>
            <h2 class="card-title">父子分块 <span class="secondary">共 {{ detailDoc.chunks.length }} 块</span></h2>
            <p class="page-desc">子块用于匹配问题，命中后回填所属父块的完整内容。</p>
          </div>
          <article v-for="{ root, children } in chunkGroups" :key="root.id" class="chunk">
            <div class="chunk-head">
              <el-tag size="small">{{ root.chunkLevel === 'PARENT' ? '父块' : '子块' }} #{{ root.chunkIndex + 1 }}</el-tag>
              <strong>{{ root.section || '正文' }}</strong>
              <span class="secondary">{{ root.tokenSize }} 字</span>
            </div>
            <p class="body-text">{{ root.content }}</p>
            <details v-if="children.length">
              <summary>检索子块（{{ children.length }}）</summary>
              <div v-for="child in children" :key="child.id" class="child">
                <div class="chunk-head">
                  <el-tag size="small" type="info">子块 #{{ child.chunkIndex + 1 }}</el-tag>
                  <strong>{{ child.section || '正文' }}</strong>
                  <span class="secondary">{{ child.tokenSize }} 字</span>
                </div>
                <p class="body-text">{{ child.content }}</p>
              </div>
            </details>
          </article>
        </section>
        <section v-else>
          <h2 class="card-title">文档原文 <span class="secondary">暂无分块</span></h2>
          <p class="body-text">{{ detailDoc.document.content || '暂无正文' }}</p>
        </section>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Upload } from '@element-plus/icons-vue'
import { knowledgeApi } from '../api'

const activeTab = ref('documents')
const metrics = [
  { key: 'docCount', label: '知识文档', icon: 'Files', tone: 'blue' },
  { key: 'chunkCount', label: '检索子块', icon: 'Connection', tone: 'teal' },
  { key: 'digestCount', label: 'AI 沉淀', icon: 'MagicStick', tone: 'violet' },
  { key: 'reviewingCount', label: '待审核', icon: 'Clock', tone: 'amber' }
]
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const stats = ref({})
const query = reactive({ page: 1, size: 10, keyword: '', kind: '', status: '' })

const uploadVisible = ref(false)
const uploading = ref(false)
const uploadForm = reactive({ title: '', category: 'OTHER' })
const fileList = ref([])
const currentFile = ref(null)

const topK = 4
const searchText = ref('VPN 频繁掉线怎么处理')
const searching = ref(false)
const searched = ref(false)
const results = ref([])

const drawerVisible = ref(false)
const detailDoc = ref(null)

// 按实际 parentId 归组，兼容没有父块的旧版单层文档。
const chunkGroups = computed(() => {
  const chunks = detailDoc.value?.chunks ?? []
  const parents = new Map()
  for (const chunk of chunks) {
    if (chunk.chunkLevel === 'PARENT') parents.set(chunk.id, [])
  }
  const groups = []
  for (const chunk of chunks) {
    const siblings = parents.get(chunk.parentId)
    if (siblings) siblings.push(chunk)
    else groups.push({ root: chunk, children: parents.get(chunk.id) ?? [] })
  }
  return groups
})

const categoryOptions = [
  { label: '网络故障', value: 'NETWORK' },
  { label: '打印机故障', value: 'PRINTER' },
  { label: '软件故障', value: 'SOFTWARE' },
  { label: '账号权限', value: 'ACCOUNT' },
  { label: '硬件故障', value: 'HARDWARE' },
  { label: '其他', value: 'OTHER' }
]

const categoryLabel = (v) => categoryOptions.find((i) => i.value === v)?.label || v || '-'
const statusLabels = { ONLINE: '已上线', REVIEWING: '待审核', REJECTED: '已驳回', PROCESSING: '处理中', FAILED: '失败' }
const statusLabel = (v) => statusLabels[v] || v
const statusType = (v) => ({ ONLINE: 'success', REVIEWING: 'warning', REJECTED: 'danger', PROCESSING: 'primary', FAILED: 'danger' }[v] || 'info')

function fileIcon(doc) {
  if (doc.kind === 'DIGEST') return { icon: 'MagicStick', tone: 'violet' }
  switch (doc.fileType?.toLowerCase()) {
    case 'pdf': return { icon: 'Reading', tone: 'red' }
    case 'md':
    case 'markdown': return { icon: 'Memo', tone: 'teal' }
    case 'txt': return { icon: 'Tickets', tone: 'slate' }
    default: return { icon: 'Document', tone: 'blue' }
  }
}

function typeLabel(doc) {
  if (doc.kind === 'DIGEST') return 'AI 沉淀'
  return doc.fileType ? `上传文档 · ${doc.fileType.toUpperCase()}` : '上传文档'
}

function filterDocuments() {
  query.page = 1
  load()
}

async function load() {
  loading.value = true
  try {
    const data = await knowledgeApi.documents({ ...query })
    rows.value = data.records
    total.value = data.total
    stats.value = await knowledgeApi.stats()
  } finally {
    loading.value = false
  }
}

function onFileChange(file) {
  currentFile.value = file.raw
  fileList.value = [file]
  if (!uploadForm.title) {
    uploadForm.title = file.name.replace(/\.[^.]+$/, '')
  }
}

function onFileRemove() {
  if (uploadForm.title === currentFile.value?.name.replace(/\.[^.]+$/, '')) uploadForm.title = ''
  currentFile.value = null
  fileList.value = []
}

async function submitUpload() {
  if (!currentFile.value) {
    ElMessage.warning('请先选择文件')
    return
  }
  const formData = new FormData()
  formData.append('file', currentFile.value)
  formData.append('title', uploadForm.title)
  formData.append('category', uploadForm.category)
  uploading.value = true
  try {
    const doc = await knowledgeApi.upload(formData)
    ElMessage.success(`上传成功，已生成 ${doc.chunkCount} 个向量分块`)
    uploadVisible.value = false
    fileList.value = []
    currentFile.value = null
    uploadForm.title = ''
    load()
  } finally {
    uploading.value = false
  }
}

async function showDetail(row) {
  detailDoc.value = await knowledgeApi.detail(row.id)
  drawerVisible.value = true
}

async function reindex(row) {
  await knowledgeApi.reindex(row.id)
  ElMessage.success('重新向量化完成')
  load()
}

async function review(row, approved) {
  const comment = approved ? '内容准确，审核通过' : '内容不完整，暂不入库'
  await knowledgeApi.review(row.id, approved, comment)
  ElMessage.success(approved ? '已审核通过并入库' : '已驳回')
  load()
}

async function remove(row) {
  const confirmed = await ElMessageBox.confirm(`删除《${row.title}》也会移除其检索向量，确定删除吗？`, '删除知识文档', {
    type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
  }).catch(() => false)
  if (!confirmed) return
  await knowledgeApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}

async function doSearch() {
  if (searching.value || !searchText.value.trim()) return
  searching.value = true
  try {
    results.value = await knowledgeApi.search(searchText.value, topK)
    searched.value = true
    if (results.value.length === 0) {
      ElMessage.info('没有召回相关片段')
    }
  } finally {
    searching.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.knowledge, .drawer-body { min-width: 0; overflow-wrap: anywhere; }
.secondary { color: var(--muted); font-size: 12px; font-weight: 400; }
.card-title .secondary { margin-left: 6px; }
.metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--gap);
}
.metric, .doc, .tab-label, .engine, .action-list, .flow, .chunk-head, .result-meta {
  display: flex;
  align-items: center;
  gap: 10px;
}
.metric { gap: 14px; padding-block: 17px; }
.metric .secondary { font-size: 13px; }
.metric strong {
  display: block;
  font-size: 28px;
  font-weight: 600;
  line-height: 1.3;
  font-variant-numeric: tabular-nums;
  margin-top: 2px;
}
.tile {
  width: 36px;
  height: 40px;
  flex: none;
  border-radius: 8px;
  font-size: 20px;
}
.metric .tile { width: 44px; height: 44px; border-radius: 11px; font-size: 22px; }
.blue { background: var(--soft); color: var(--primary); }
.teal { background: #e6f8f7; color: #078984; }
.violet { background: #f1efff; color: #7053de; }
.amber { background: #fff5e4; color: #d88406; }
.slate { background: #edf2f9; color: #546b8b; }
.red { background: #ffefef; color: #d84747; }

.workspace { position: relative; container-type: inline-size; padding-top: 14px; }
.engine {
  position: absolute;
  z-index: 2;
  right: 20px;
  top: 24px;
  max-width: calc(100% - 320px);
  gap: 6px;
  white-space: nowrap;
}
.engine .el-icon { font-size: 15px; }
.engine span { color: var(--text); overflow: hidden; text-overflow: ellipsis; }
.engine span + .el-icon { margin-left: 10px; }
.workspace :deep(.el-tabs__header) { margin-bottom: 18px; }
.workspace :deep(.el-tabs__nav-wrap::after) { height: 1px; background: var(--line); }
.workspace :deep(.el-tabs__item) { height: 44px; padding-bottom: 9px; }
.workspace :deep(.el-tabs__item:not(.is-active,:hover)) { color: var(--muted); }
.tab-label { gap: 7px; }
.tab-label .el-icon { font-size: 18px; }
.filters {
  display: grid;
  grid-template-columns: minmax(0, 320px) repeat(2, minmax(0, 150px)) auto;
  gap: 12px;
  justify-content: start;
  margin-bottom: 18px;
}
.filters > *, .doc-info, .search-bar .el-input { min-width: 0; }
.documents { min-height: 108px; }
table {
  table-layout: fixed;
  width: 100%;
  border-spacing: 0;
  text-align: left;
  font-size: 13px;
}
th, td { padding: 13px 10px; border-bottom: 1px solid var(--line); }
th { background: #f5f8fd; padding-block: 11px; color: #536680; font-weight: 600; }
th:first-child { border-radius: 9px 0 0 9px; }
th:last-child { border-radius: 0 9px 9px 0; }
tbody tr { transition: background .16s; }
tbody tr:hover { background: #f7faff; }
.count { width: 88px; text-align: center; font-variant-numeric: tabular-nums; }
.status { width: 96px; text-align: center; }
.owner { width: 168px; }
.actions { width: 186px; text-align: right; }
.action-list { justify-content: flex-end; flex-wrap: wrap; gap: 6px; }
.action-list .el-button { margin: 0; font-size: 13px; }
.danger { color: var(--danger); }
.doc-link {
  display: block;
  max-width: 100%;
  color: var(--text);
  background: transparent;
  font-size: 14px;
  font-weight: 500;
  text-align: left;
  padding: 0;
  margin-bottom: 3px;
  border: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.doc-link:hover { color: var(--primary); }
.sep { margin: 0 2px; }
.mobile-only { display: none; }
.pager { margin-top: 18px; justify-content: flex-end; }

.search-panel { padding: 20px; border-radius: 10px; background: #f5f8ff; }
.flow { flex-wrap: wrap; gap: 8px; color: var(--primary); font-size: 13px; }
.flow span {
  padding: 3px 10px;
  background: white;
  border: 1px solid #dce8ff;
  border-radius: 6px;
  color: #395d93;
}
.search-panel .page-desc { margin-top: 10px; }
.search-bar { display: flex; gap: 10px; margin-top: 16px; }
.results, .drawer-body, .chunks {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 14px;
}
.results { min-height: 140px; margin-top: 20px; }
.result, .chunk { padding: 16px; border: 1px solid var(--line); border-radius: 10px; }
.result h3 { display: flex; align-items: baseline; gap: 9px; font-size: 15px; font-weight: 600; }
.rank {
  flex: none;
  width: 24px;
  line-height: 24px;
  font-size: 13px;
  background: var(--soft);
  color: var(--primary);
  border-radius: 6px;
  text-align: center;
}
.score { color: var(--muted); font-size: 12px; }
.score strong { margin-left: 4px; color: var(--primary); font-size: 16px; font-variant-numeric: tabular-nums; }
.result-meta { margin-top: 10px; flex-wrap: wrap; gap: 6px; }
.result-meta > span:first-child { margin-right: 10px; }
.body-text { font-size: 14px; color: var(--el-text-color-regular); line-height: 1.85; margin-top: 10px; white-space: pre-wrap; }

.uploader { width: 100%; min-width: 0; line-height: 1.7; }
.uploader :deep(.el-upload-dragger) { padding: 24px 12px; }
.uploader .secondary { margin-top: 5px; }
.uploader strong, .upload-icon { color: var(--primary); }
.upload-icon { font-size: 34px; }
.upload-tip { margin: 0 0 18px; }
.drawer-body { gap: 18px; }
.drawer-body .doc .el-tag { flex: none; margin-left: auto; }
.doc-meta {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin: 0;
  padding: 16px;
  border-radius: 10px;
  background: var(--bg);
  font-size: 13px;
}
.doc-meta div { display: flex; gap: 10px; }
.doc-meta dt { flex: none; min-width: 4em; color: var(--muted); }
.doc-meta dd { margin: 0; }
.chunk-head { font-size: 13px; flex-wrap: wrap; gap: 8px; }
.chunk-head .secondary { margin-left: auto; }
.chunk details { border-top: 1px solid var(--line); margin-top: 14px; }
.chunk summary { cursor: pointer; color: var(--primary); font-size: 13px; font-weight: 500; padding-top: 12px; }
.child { padding: 12px; margin-top: 12px; background: #f8faff; border-left: 2px solid #c2d7fa; border-radius: 0 8px 8px 0; }
.child .body-text { font-size: 13px; }

@container (max-width: 700px) {
  .engine { position: static; max-width: none; margin-bottom: 12px; }
  .engine span + .el-icon { margin-left: 2px; }
  table, tbody { display: block; }
  thead { display: none; }
  tbody tr {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    align-items: center;
    gap: 10px;
    padding: 14px 0 10px;
    border-top: 1px solid var(--line);
  }
  td { padding: 0; border: 0; }
  .status, .count { width: auto; text-align: right; }
  .status { grid-area: 1 / 2; align-self: start; }
  .count { grid-area: 2 / 2; color: var(--muted); font-size: 12px; }
  .owner { width: auto; display: flex; align-items: center; flex-wrap: wrap; gap: 2px 8px; }
  .actions { width: auto; grid-column: 1 / -1; }
  .action-list { gap: 12px; }
  .action-list .el-button { min-height: 32px; }
  .mobile-only { display: inline; }
  .doc-link { white-space: normal; }
  .pager { justify-content: center; }
}
@container (max-width: 520px) {
  .filters { grid-template-columns: repeat(2, minmax(0, 1fr)) auto; gap: 10px; }
  .filters .el-input { grid-column: 1 / -1; }
  .search-panel, .result { padding: 12px; }
  .flow { gap: 5px; font-size: 12px; }
  .flow span { padding: 3px 6px; }
  .result-meta > span:first-child { width: 100%; }
  .pager :deep(.el-pagination__total) { width: 100%; margin: 0; justify-content: center; }
}
@media (max-width: 760px) {
  .metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .metric { padding: 13px; gap: 10px; }
  .metric .tile { width: 36px; height: 36px; font-size: 19px; }
  .metric strong { font-size: 22px; }
}
@media (max-width: 480px) {
  .doc-meta div { display: grid; gap: 3px; }
  .chunk { padding: 12px; }
}
</style>
