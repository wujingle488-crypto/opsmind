<template>
  <div class="page-stack users">
    <header>
      <h1 class="page-title">用户管理</h1>
      <p class="page-desc">按角色查找成员，查看部门、技能与联系方式，管理账号启用状态</p>
    </header>

    <section class="page-card">
      <div class="flex-between">
        <h2 class="card-title">用户列表 <span class="count">{{ rows.length }}</span></h2>
        <div class="summary">
          <span class="status active">已启用 <b>{{ enabledCount }}</b></span>
          <span class="status">已禁用 <b>{{ rows.length - enabledCount }}</b></span>
        </div>
      </div>
      <el-form class="filters" :model="query" @submit.prevent="search">
        <el-input v-model="query.keyword" :prefix-icon="Search" placeholder="搜索姓名或账号" aria-label="姓名或账号" clearable />
        <el-select v-model="query.role" aria-label="角色" placeholder="全部角色" clearable>
          <el-option v-for="(label, value) in roles" :key="value" :label="label" :value="value" />
        </el-select>
        <el-button type="primary" native-type="submit" :loading="loading">查询</el-button>
        <el-button :disabled="loading" @click="reset">重置</el-button>
      </el-form>

      <div v-loading="loading" class="results">
        <el-table class="desktop" :data="pageRows" row-key="id" empty-text="暂无匹配用户">
          <el-table-column prop="id" label="ID" width="64" show-overflow-tooltip />
          <el-table-column label="姓名 / 账号" min-width="168">
            <template #default="{ row }">
              <div class="identity">
                <el-avatar :size="36" :class="row.role">{{ initial(row) }}</el-avatar>
                <div>
                  <b :title="row.realName">{{ row.realName || '—' }}</b>
                  <small :title="row.username">{{ row.username }}</small>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="角色" width="100">
            <template #default="{ row }">
              <el-tag size="small" :class="row.role" :type="roleType(row.role)">{{ roleLabel(row.role) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="部门 / 手机号" min-width="145">
            <template #default="{ row }">
              <div class="department">
                <span :title="row.dept">{{ row.dept || '—' }}</span>
                <small :title="row.phone">{{ row.phone || '—' }}</small>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="skills" label="技能标签" min-width="150">
            <template #default="{ row }">
              <div v-if="row.skills" class="skills">
                <span v-for="(skill, i) in splitSkills(row.skills)" :key="i">{{ skill }}</span>
              </div>
              <small v-else>—</small>
            </template>
          </el-table-column>
          <el-table-column label="账号状态" width="100">
            <template #default="{ row }">
              <span class="status" :class="{ active: row.status === 1 }">{{ row.status === 1 ? '已启用' : '已禁用' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" align="center" width="78">
            <template #default="{ row }">
              <el-button link :type="row.status === 1 ? 'danger' : 'success'"
                         :disabled="row.username === 'admin'" @click="toggle(row)">
                {{ row.status === 1 ? '禁用' : '启用' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="compact">
          <el-empty v-if="!loading && !rows.length" description="暂无匹配用户" :image-size="72" />
          <article v-for="row in pageRows" :key="row.id">
            <header class="identity">
              <el-avatar :size="36" :class="row.role">{{ initial(row) }}</el-avatar>
              <div>
                <b>{{ row.realName || '—' }}</b>
                <small>{{ row.username }} · ID {{ row.id }}</small>
              </div>
              <el-tag size="small" :class="row.role" :type="roleType(row.role)">{{ roleLabel(row.role) }}</el-tag>
            </header>
            <dl>
              <dt>部门</dt><dd>{{ row.dept || '—' }}</dd>
              <dt>手机号</dt><dd>{{ row.phone || '—' }}</dd>
              <dt>技能标签</dt><dd>{{ row.skills || '—' }}</dd>
            </dl>
            <footer class="flex-between">
              <span class="status" :class="{ active: row.status === 1 }">{{ row.status === 1 ? '已启用' : '已禁用' }}</span>
              <el-button plain size="small" :type="row.status === 1 ? 'danger' : 'success'"
                         :disabled="row.username === 'admin'" @click="toggle(row)">
                {{ row.status === 1 ? '禁用' : '启用' }}
              </el-button>
            </footer>
          </article>
        </div>
      </div>

      <footer v-if="rows.length > pageSize" class="pagination flex-between">
        <span>共 {{ rows.length }} 位用户，每页 {{ pageSize }} 位</span>
        <el-pagination v-model:current-page="page" background :page-size="pageSize" :pager-count="5"
                       :total="rows.length" layout="prev, pager, next" />
      </footer>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { authApi } from '../api'

const rows = ref([])
const loading = ref(false)
const query = reactive({ role: '', keyword: '' })

const roles = { ADMIN: '管理员', ENGINEER: '运维人员', USER: '普通用户' }
const roleLabel = (v) => roles[v] || v
const roleType = (v) => v === 'USER' ? 'info' : 'primary'
const initial = (row) => Array.from(row.realName || row.username || '—')[0].toUpperCase()
const splitSkills = (skills) => skills.split(/[,，、;；]/).map((s) => s.trim()).filter(Boolean)

const page = ref(1)
const pageSize = 10
const pageRows = computed(() => rows.value.slice((page.value - 1) * pageSize, page.value * pageSize))
const enabledCount = computed(() => rows.value.filter((row) => row.status === 1).length)

function search() {
  if (loading.value) return
  page.value = 1
  return load()
}

function reset() {
  query.keyword = ''
  query.role = ''
  return search()
}

async function load() {
  loading.value = true
  try {
    rows.value = await authApi.users({ ...query })
    page.value = Math.min(page.value, Math.ceil(rows.value.length / pageSize) || 1)
  } finally {
    loading.value = false
  }
}

async function toggle(row) {
  await authApi.updateStatus(row.id, row.status === 1 ? 0 : 1)
  ElMessage.success('操作成功')
  load()
}

onMounted(load)
</script>

<style scoped>
.users { container-type: inline-size; font-variant-numeric: tabular-nums; }
.card-title, .summary, .identity, .status { display: flex; align-items: center; }
.card-title, .identity { gap: 10px; }
.count {
  padding: 1px 9px;
  border-radius: 12px;
  color: var(--primary);
  background: var(--soft);
  font-size: 13px;
}
.summary { gap: 20px; }
.status { gap: 7px; font-size: 13px; color: var(--muted); }
.status::before {
  content: '';
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--subtle);
}
.status.active::before { background: var(--success); }
b { font-weight: 600; color: var(--text); }
.filters {
  display: grid;
  grid-template-columns: minmax(0, 300px) minmax(0, 164px) auto auto;
  justify-content: start;
  gap: 12px;
  margin: 20px 0 16px;
}
.filters .el-button { margin: 0; }
.results { min-height: 92px; }
.identity > div { min-width: 0; flex: 1; }
.el-avatar {
  flex-shrink: 0;
  font-weight: 600;
  font-size: 15px;
  background: #eaf0f8;
  color: #516b90;
}
.el-avatar.ENGINEER { color: var(--primary); background: var(--soft); }
.el-avatar.ADMIN, .el-tag.ADMIN { color: #6953c3; background: #f0edff; }
small { font-size: 12px; color: var(--muted); }
.desktop :is(.identity b, small, .department span) {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.skills { display: flex; flex-wrap: wrap; gap: 5px; }
.skills span {
  color: #536680;
  background: var(--bg);
  padding: 2px 7px;
  border-radius: 5px;
  font-size: 12px;
  overflow-wrap: anywhere;
  word-break: normal;
}
.pagination { margin-top: 18px; font-size: 13px; color: var(--muted); }
.compact { display: none; }
@container (max-width: 864px) {
  .desktop { display: none; }
  .compact {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 300px), 1fr));
    gap: 12px;
  }
  .compact article { padding: 14px; border: 1px solid var(--line); border-radius: 10px; overflow-wrap: anywhere; }
  .compact small { display: block; }
  .compact dl {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    gap: 6px 16px;
    margin: 14px 0;
    font-size: 13px;
  }
  .compact dt { color: var(--muted); }
  .compact dd { margin: 0; }
  .compact footer { padding-top: 10px; border-top: 1px solid var(--line); }
  .compact .el-button { min-height: 32px; padding-inline: 16px; }
}
@container (max-width: 570px) {
  .filters { grid-template-columns: minmax(0, 1fr) auto auto; gap: 9px; margin: 14px 0; }
  .filters .el-input { grid-column: 1 / -1; }
  .filters .el-button { padding-inline: 12px; }
  .summary { gap: 12px; }
  .status { font-size: 12px; gap: 5px; }
  .pagination { justify-content: center; }
  .pagination .el-pagination { justify-content: center; }
}
</style>
