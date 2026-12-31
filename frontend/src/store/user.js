import { reactive } from 'vue'
import { USER_KEY } from '../api'

export const state = reactive({
  user: JSON.parse(localStorage.getItem(USER_KEY) || 'null')
})

export function setUser(user) {
  state.user = user
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function clearUser() {
  state.user = null
  localStorage.removeItem(USER_KEY)
}

export function isAdmin() {
  return state.user?.role === 'ADMIN'
}

export function isEngineer() {
  return state.user?.role === 'ENGINEER'
}
