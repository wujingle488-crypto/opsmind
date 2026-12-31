<template>
  <div class="page-stack profile">
    <header>
      <h1 class="page-title">个人中心</h1>
      <p class="page-desc">查看账号身份，维护个人资料与登录密码</p>
    </header>

    <div class="profile-layout">
      <aside class="page-card identity" aria-label="当前账号">
        <div class="person">
          <el-avatar :size="76">{{ initial }}</el-avatar>
          <div>
            <h2>{{ identity.realName || form.username || '—' }}</h2>
            <el-tag size="small" aria-label="角色">{{ form.roleLabel || '—' }}</el-tag>
          </div>
        </div>
        <dl>
          <dt><el-icon><User /></el-icon>账号</dt>
          <dd>{{ form.username || '—' }}</dd>
          <dt><el-icon><OfficeBuilding /></el-icon>部门</dt>
          <dd>{{ identity.dept || '未填写' }}</dd>
          <dt><el-icon><Phone /></el-icon>手机号</dt>
          <dd>{{ identity.phone || '未填写' }}</dd>
          <dt><el-icon><Message /></el-icon>邮箱</dt>
          <dd>{{ identity.email || '未填写' }}</dd>
        </dl>
      </aside>

      <div class="page-stack settings">
        <section class="page-card">
          <h2 class="card-title"><el-icon><Postcard /></el-icon>个人资料</h2>
          <el-form v-loading="loading" :disabled="loading || !form.username" :model="form" label-position="top" class="fields" @submit.prevent="saveProfile">
            <el-form-item label="姓名">
              <el-input v-model="form.realName" autocomplete="name" placeholder="请输入姓名" />
            </el-form-item>
            <el-form-item label="部门">
              <el-input v-model="form.dept" autocomplete="organization" placeholder="请输入所在部门" />
            </el-form-item>
            <el-form-item label="手机号">
              <el-input v-model="form.phone" inputmode="tel" autocomplete="tel" placeholder="请输入手机号" />
            </el-form-item>
            <el-form-item label="邮箱">
              <el-input v-model="form.email" inputmode="email" autocomplete="email" placeholder="请输入邮箱地址" />
            </el-form-item>
            <footer>
              <el-button type="primary" native-type="submit">保存资料</el-button>
            </footer>
          </el-form>
        </section>

        <section class="page-card">
          <h2 class="card-title"><el-icon><Lock /></el-icon>账号安全</h2>
          <el-form :model="password" label-position="top" class="fields" @submit.prevent="savePassword">
            <el-form-item label="原密码">
              <el-input v-model="password.oldPassword" type="password" show-password
                        autocomplete="current-password" placeholder="请输入当前登录密码" />
            </el-form-item>
            <el-form-item label="新密码">
              <el-input v-model="password.newPassword" type="password" show-password
                        autocomplete="new-password" placeholder="请输入新密码" />
            </el-form-item>
            <footer>
              <p>修改密码后，请使用新密码重新登录。</p>
              <el-button type="primary" plain native-type="submit">修改密码</el-button>
            </footer>
          </el-form>
        </section>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { authApi } from '../api'
import { setUser, state } from '../store/user'

const form = reactive({ username: '', roleLabel: '', realName: '', dept: '', phone: '', email: '' })
const password = reactive({ oldPassword: '', newPassword: '' })
const loading = ref(true)
const identity = computed(() => state.user || {})
const initial = computed(() => Array.from(identity.value.realName || form.username || '—')[0].toUpperCase())

async function load() {
  loading.value = true
  try {
    const me = await authApi.me()
    Object.assign(form, me)
    setUser(me)
  } finally {
    loading.value = false
  }
}

async function saveProfile() {
  await authApi.updateProfile({
    realName: form.realName,
    dept: form.dept,
    phone: form.phone,
    email: form.email
  })
  ElMessage.success('资料已更新')
  load()
}

async function savePassword() {
  if (!password.oldPassword || !password.newPassword) {
    ElMessage.warning('请填写完整')
    return
  }
  await authApi.changePassword({ ...password })
  ElMessage.success('密码修改成功，请重新登录')
  password.oldPassword = ''
  password.newPassword = ''
}

onMounted(load)
</script>

<style scoped>
.profile { container-type: inline-size; }
.profile-layout {
  display: grid;
  grid-template-columns: clamp(254px, 27%, 330px) minmax(0, 1fr);
  align-items: start;
  gap: var(--gap);
}
.identity {
  padding: 0;
  overflow: hidden;
  overflow-wrap: anywhere;
}
.identity::before {
  content: '';
  display: block;
  height: 94px;
  background:
    linear-gradient(90deg, #ffffff40 1px, transparent 1px) center / 24px 24px,
    linear-gradient(#ffffff40 1px, transparent 1px) center / 24px 24px,
    linear-gradient(115deg, #eaf3ff, #ccdeff 54%, #e7f6ff);
}
.person {
  margin: -38px 18px 22px;
  text-align: center;
}
.person .el-avatar {
  flex-shrink: 0;
  background: linear-gradient(135deg, var(--accent), var(--primary) 75%);
  border: 4px solid var(--surface);
  box-shadow: 0 3px 10px #2563eb1a;
  font-size: 28px;
  font-weight: 600;
}
.person h2 { margin: 10px 0 6px; font-size: 19px; font-weight: 600; }
.identity dl {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 16px 12px;
  margin: 0 20px;
  padding: 20px 0 24px;
  border-top: 1px solid var(--line);
  font-size: 13px;
}
.identity dt, .card-title {
  display: flex;
  align-items: center;
  gap: 8px;
}
.identity dt { color: var(--muted); align-self: start; }
.identity dt .el-icon { font-size: 16px; }
.identity dd { margin: 0; text-align: right; font-variant-numeric: tabular-nums; }
.settings { min-width: 0; }
.settings .page-card { padding: var(--inset); }
.card-title .el-icon { font-size: 19px; color: var(--primary); }
.fields {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px 22px;
  margin-top: 20px;
}
.fields .el-form-item { margin: 0; min-width: 0; }
.fields :deep(.el-form-item__label) { font-size: 13px; margin-bottom: 7px; }
.fields footer {
  grid-column: 1 / -1;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 2px;
  padding-top: 18px;
  border-top: 1px solid var(--line);
}
.fields footer p { margin-right: auto; font-size: 12px; color: var(--muted); }
.fields .el-button { min-width: 100px; }
@container (max-width: 815px) {
  .profile-layout { grid-template-columns: minmax(0, 1fr); }
  .identity::before { display: none; }
  .identity { background: linear-gradient(120deg, var(--soft), var(--surface) 60%); }
  .person { margin: 16px; display: flex; align-items: center; gap: 14px; text-align: left; }
  .person h2 { margin-top: 0; }
  .identity dl { margin: 0 16px; gap: 10px; padding: 14px 0; }
}
@container (max-width: 490px) {
  .fields { grid-template-columns: minmax(0, 1fr); gap: 14px; margin-top: 16px; }
  .fields .el-button { width: 100%; }
  .fields footer { padding-top: 14px; }
}
</style>
