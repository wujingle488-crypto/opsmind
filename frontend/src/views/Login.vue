<template>
  <div class="login-page">
    <div class="login-left">
      <div class="logo"><OpsMark inverse :size="44" />OpsMind</div>
      <div class="intro">
        <h1>智能 IT 运维工作台</h1>
        <p>多智能体协同检索企业知识，从故障排查跟进到工单解决。</p>
      </div>
      <OpsNetwork class="illustration" />
      <ul class="feature-list">
        <li><el-icon><ChatDotRound /></el-icon> AI 对话诊断</li>
        <li><el-icon><Collection /></el-icon> RAG 知识检索</li>
        <li><el-icon><Cpu /></el-icon> Agent 建单与派单</li>
        <li><el-icon><DataLine /></el-icon> 运维数据分析</li>
      </ul>
    </div>

    <div class="login-right">
      <el-card class="login-card" shadow="never">
        <h2 class="page-title">{{ isRegister ? '注册新账号' : '欢迎登录 OpsMind' }}</h2>
        <div class="card-desc">{{ isRegister ? '注册后默认为普通员工角色' : '请使用企业账号登录运维服务平台' }}</div>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @keyup.enter="submit">
          <el-form-item label="账号" prop="username">
            <el-input v-model="form.username" placeholder="请输入账号" size="large" :prefix-icon="User" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" type="password" show-password placeholder="请输入密码"
                      size="large" :prefix-icon="Lock" />
          </el-form-item>
          <template v-if="isRegister">
            <el-form-item label="姓名" prop="realName">
              <el-input v-model="form.realName" placeholder="请输入真实姓名" size="large" />
            </el-form-item>
            <el-form-item label="部门">
              <el-input v-model="form.dept" placeholder="例如：市场部" size="large" />
            </el-form-item>
          </template>

          <el-button type="primary" size="large" class="submit-btn" :loading="loading" @click="submit">
            {{ isRegister ? '立即注册' : '登录' }} <el-icon><Right /></el-icon>
          </el-button>
        </el-form>

        <div class="switch-line">
          <span>{{ isRegister ? '已有账号？' : '还没有账号？' }}</span>
          <el-link type="primary" underline="never" @click="toggleMode">
            {{ isRegister ? '返回登录' : '注册账号' }}
          </el-link>
        </div>
      </el-card>
      <div class="tips">
        <span>演示账号</span> admin / zhangwei / wangxm
        <span>密码</span> 123456
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import OpsMark from '../components/OpsMark.vue'
import OpsNetwork from '../components/OpsNetwork.vue'
import { authApi } from '../api'
import { setUser } from '../store/user'

const router = useRouter()
const isRegister = ref(false)
const loading = ref(false)
const formRef = ref()

const form = reactive({
  username: 'admin',
  password: '123456',
  realName: '',
  dept: ''
})

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }]
}

function toggleMode() {
  isRegister.value = !isRegister.value
}

async function submit() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      if (isRegister.value) {
        await authApi.register({ ...form })
        ElMessage.success('注册成功，请登录')
        isRegister.value = false
      } else {
        const data = await authApi.login({ username: form.username, password: form.password })
        localStorage.setItem('opsmind-token', data.token)
        setUser(data.user)
        ElMessage.success('登录成功')
        router.push('/chat')
      }
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.login-page {
  display: grid; grid-template-columns: 52fr 48fr; min-height: 100vh; min-height: 100dvh;
  background: radial-gradient(ellipse at 85% 0%, #e6efff, transparent 52%), var(--bg);
}
.login-left {
  display: flex; flex-direction: column; justify-content: center; color: white;
  padding: clamp(32px, 6vh, 72px) 6vw; gap: clamp(30px, 5vh, 64px);
  background: radial-gradient(ellipse at 66% 60%, #60a5fa75, transparent 55%),
              linear-gradient(150deg, #102e73 0%, #225bdd 58%, #2563eb);
}
.logo, .feature-list li, .switch-line { display: flex; align-items: center; gap: 10px; }
.logo { font-size: 26px; font-weight: 700; letter-spacing: -.5px; }
.intro { margin-top: auto; }
h1 { font-size: clamp(28px, 3.1vw, 52px); line-height: 1.3; letter-spacing: .01em; font-weight: 600; }
.intro p { max-width: 31em; font-size: 16px; line-height: 1.9; margin-top: 15px; color: #e1edff; }
.illustration { width: 112%; max-height: 39vh; align-self: center; }
.feature-list {
  display: grid; grid-template-columns: repeat(2, 1fr); gap: 18px;
  list-style: none; margin: auto 0 0; padding: 24px 0 0; border-top: 1px solid #ffffff3d;
}
.feature-list .el-icon { color: #bdeaff; font-size: 20px; }
.login-right { display: flex; flex-direction: column; align-items: center; justify-content: center; padding: 32px; }
.login-card {
  width: min(100%, 432px); border-radius: 16px; border: 1px solid #edf2fa;
  --el-card-padding: clamp(24px, 3vw, 40px); box-shadow: 0 15px 50px #193c8212;
}
.card-desc { color: var(--muted); margin: 7px 0 28px; }
.login-card :deep(.el-form-item) { margin-bottom: 21px; }
.login-card :deep(.el-input__wrapper) { padding-inline: 14px; }
.login-card :deep(.el-input__prefix) { font-size: 18px; color: var(--muted); }
.submit-btn { width: 100%; margin-top: 6px; font-size: 15px; }
.submit-btn .el-icon { margin-left: 8px; }
.switch-line { justify-content: center; margin-top: 24px; color: var(--muted); gap: 4px; }
.tips { margin-top: 24px; font-size: 12px; color: var(--muted); text-align: center; line-height: 2; }
.tips span { margin-right: 4px; }
.tips span + span { margin-left: 12px; }
@media (max-width: 880px) {
  .login-page { display: flex; flex-direction: column; }
  .login-left { gap: 12px; padding: 24px 7vw 60px; position: relative; }
  .illustration { position: absolute; width: 42%; right: 2%; top: 10%; max-height: 75%; }
  .feature-list, .intro p { display: none; }
  h1 { font-size: 18px; }
  .login-right { margin-top: -40px; padding: 0 16px 24px; z-index: 1; }
}
</style>
