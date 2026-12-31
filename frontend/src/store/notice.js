import { reactive } from 'vue'
import { ticketApi } from '../api'
import { isEngineer } from './user'

export const noticeState = reactive({
  items: [],
  count: 0
})

export async function refreshNotices() {
  if (!isEngineer()) {
    noticeState.items = []
    noticeState.count = 0
    return
  }
  try {
    const items = await ticketApi.notices()
    noticeState.items = items || []
    noticeState.count = noticeState.items.length
  } catch {
    // 轮询失败时保留上次结果，避免红点闪断
  }
}

export async function markNoticesRead() {
  if (!noticeState.count) return
  await ticketApi.readNotices()
  noticeState.items = []
  noticeState.count = 0
}
