<template>
  <el-container class="layout" @keydown.esc="navOpen = false">
    <button v-if="navOpen" class="scrim" aria-label="收起导航" @click="navOpen = false" />
    <el-aside id="navigation" width="224px" class="aside" :class="{ open: navOpen }">
      <router-link class="brand" to="/chat" @click="navOpen = false">
        <OpsMark :size="42" />
        <span>OpsMind<small>智能 IT 运维工单管理</small></span>
      </router-link>
      <div class="section-label">工作空间</div>
      <el-menu :default-active="activeMenu" router class="menu" background-color="transparent"
               text-color="#c9d4e5" active-text-color="#fff" @select="navOpen = false">
        <el-menu-item index="/chat"><el-icon><ChatLineRound /></el-icon>AI 智能助手<el-icon class="spark"><MagicStick /></el-icon></el-menu-item>
        <el-menu-item index="/tickets">
          <el-icon><Tickets /></el-icon>工单管理
          <i v-if="noticeState.count" class="badge" :aria-label="`${noticeState.count} 条新派单`">{{ noticeState.count }}</i>
        </el-menu-item>
        <el-menu-item index="/knowledge"><el-icon><Collection /></el-icon>知识库</el-menu-item>
        <el-menu-item index="/dashboard"><el-icon><DataLine /></el-icon>数据看板</el-menu-item>
        <el-menu-item v-if="isAdmin()" index="/users"><el-icon><User /></el-icon>用户管理</el-menu-item>
      </el-menu>
      <div class="aside-footer">
        <svg viewBox="0 0 200 52" fill="none" aria-hidden="true">
          <path v-for="n in 8" :key="n" :opacity=".16 + n * .075" stroke="#60a5fa"
                :d="`M-5 ${24+n*3} Q48 ${-20+n*8} 96 27 T205 ${6+n*5}`" />
        </svg>
        <div><el-icon><Cpu /></el-icon> LangChain4j · RAG · Agent</div>
      </div>
    </el-aside>
    <el-container class="workspace" :inert="navOpen">
      <el-header class="header">
        <div class="header-left">
          <button class="nav-trigger" aria-controls="navigation" aria-label="展开导航" :aria-expanded="navOpen" @click="navOpen = true">
            <el-icon><Expand /></el-icon>
          </button>
          <span class="title">{{ route.meta.title || 'OpsMind' }}</span>
        </div>
        <div class="header-right">
          <span class="health" title="系统运行中"><i></i><span>系统运行中</span></span>
          <el-dropdown trigger="click" @command="handleCommand">
            <button class="user" :aria-label="`账户菜单：${state.user?.realName}`">
              <el-avatar :size="36" class="avatar">{{ state.user?.realName?.slice(0, 1) }}</el-avatar>
              <span class="user-name">{{ state.user?.realName }}<small>{{ state.user?.roleLabel }}</small></span>
              <el-icon><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile"><el-icon><User /></el-icon>个人中心</el-dropdown-item>
                <el-dropdown-item command="logout" divided><el-icon><SwitchButton /></el-icon>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main ref="main" class="main">
        <router-view v-slot="{ Component }">
          <transition name="page" mode="out-in" @before-enter="resetScroll">
            <component :is="Component" :key="route.path" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, ref, onBeforeUnmount, onMounted } from 'vue'
import OpsMark from '../components/OpsMark.vue'
import { useRoute, useRouter } from 'vue-router'
import { authApi } from '../api'
import { state, clearUser, isAdmin, isEngineer } from '../store/user'
import { noticeState, refreshNotices } from '../store/notice'

const route = useRoute()
const router = useRouter()
const main = ref()
const navOpen = ref(false)
const media = window.matchMedia('(max-width: 1024px)')
const closeNav = () => { navOpen.value = false }
media.addEventListener('change', closeNav)
let noticeTimer
onMounted(() => {
  if (!isEngineer()) return
  refreshNotices()
  noticeTimer = setInterval(refreshNotices, 4000)
})
onBeforeUnmount(() => {
  media.removeEventListener('change', closeNav)
  clearInterval(noticeTimer)
})
function resetScroll() {
  main.value?.$el?.scrollTo(0, 0)
}

const activeMenu = computed(() => {
  if (route.path.startsWith('/tickets')) return '/tickets'
  return route.path
})

async function handleCommand(command) {
  if (command === 'profile') {
    router.push('/profile')
    return
  }
  try {
    await authApi.logout()
  } catch (e) {
    // 忽略登出接口异常
  }
  clearUser()
  localStorage.removeItem('opsmind-token')
  router.push('/login')
}
</script>

<style scoped>
.layout { height: 100vh; height: 100dvh; }
.workspace { min-width: 0; }
.aside { background: var(--nav); display: flex; flex-direction: column; }
.brand, .header, .header-left, .header-right, .health, .user, .aside-footer div {
  display: flex; align-items: center; gap: 10px;
}
.brand { padding: 24px 18px; color: white; text-decoration: none; font-size: 23px; font-weight: 700; line-height: 1.3; }
.brand small { display: block; margin-top: 4px; color: #adbed7; font-size: 12px; font-weight: 400; }
.section-label { border-top: 1px solid #ffffff12; padding: 24px 26px 8px; font-size: 12px; color: #8fa5c3; }
.menu { border: none; }
.menu :deep(.el-menu-item) {
  position: relative; margin: 5px 12px; padding: 0 14px;
  border-radius: 8px; height: 46px; transition: background-color .18s, color .18s;
}
.menu :deep(.el-menu-item .el-icon) { margin-right: 11px; width: 20px; font-size: 19px; }
.menu :deep(.el-menu-item .spark) { margin: 0 0 0 auto; font-size: 15px; color: #93c5fd; }
.menu :deep(.el-menu-item:hover) { background: #ffffff0d; }
.menu :deep(.el-menu-item.is-active) { background: #2563eb45; font-weight: 600; }
.menu :deep(.el-menu-item.is-active)::before {
  content: ''; position: absolute; inset: 11px auto 11px 0; width: 3px;
  border-radius: 2px; background: var(--accent);
}
.aside-footer { margin-top: auto; color: #a6bbd7; font-size: 12px; padding: 24px 0; }
.aside-footer > svg { display: block; width: 100%; margin-bottom: 16px; }
.aside-footer div { justify-content: center; gap: 6px; }
.header {
  height: 64px; background: white; justify-content: space-between;
  border-bottom: 1px solid var(--line); padding: 0 var(--inset);
}
.header .title { font-size: 16px; font-weight: 600; color: var(--text); }
.menu :deep(.el-menu-item) .badge {
  margin-left: auto; min-width: 18px; height: 18px; padding: 0 5px; border-radius: 9px;
  background: #ef4444; color: #fff; font-size: 11px; line-height: 18px; text-align: center; font-style: normal;
}
.header-right { gap: 20px; }
.health { color: var(--muted); font-size: 12px; border-right: 1px solid var(--line); padding: 2px 20px 2px 0; }
.health i { width: 7px; height: 7px; border-radius: 50%; background: var(--success); box-shadow: 0 0 0 4px #22c55e1a; }
.user, .nav-trigger { border: 0; background: transparent; padding: 0; color: var(--muted); }
.user:hover, .user[aria-expanded="true"] { color: var(--primary); }
.avatar { background: var(--soft); color: var(--primary); font-weight: 600; }
.user-name { text-align: left; color: var(--text); font-weight: 600; line-height: 1.5; max-width: 12em; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.user-name small { display: block; font-weight: 400; font-size: 12px; color: var(--muted); }
.main { padding: var(--inset); overflow: auto; }
.page-enter-active { transition: opacity .18s ease; }
.page-enter-from { opacity: 0; }
.scrim, .nav-trigger { display: none; }
@media (max-width: 1024px) {
  .nav-trigger { display: grid; place-items: center; width: 32px; height: 40px; font-size: 20px; }
  .scrim { display: block; position: fixed; inset: 0; z-index: 1000; background: #101f364d; border: 0; }
  .aside { position: fixed; inset: 0 auto 0 0; z-index: 1001; visibility: hidden; transform: translateX(-100%); transition: transform .2s, visibility .2s; }
  .aside.open { visibility: visible; transform: none; }
}
@media (max-width: 620px) {
  .user-name, .health span { display: none; }
  .header-right { gap: 12px; }
  .health { border: 0; padding: 0; }
  .header-left, .user { gap: 5px; }
}
</style>
