import { defineStore } from 'pinia'

// 读取本地缓存的用户信息；缓存被写坏时回退为 null，避免整站白屏
function readCachedUser() {
  try {
    return JSON.parse(localStorage.getItem('waimai_user') || 'null')
  } catch (e) {
    localStorage.removeItem('waimai_user')
    localStorage.removeItem('waimai_token')
    return null
  }
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('waimai_token') || '',
    user: readCachedUser()
  }),
  getters: {
    isLogin: s => !!s.token,
    role: s => (s.user ? s.user.role : -1),
    roleText: s => ['顾客', '商家', '管理员'][s.user?.role ?? 3]
  },
  actions: {
    setLogin(token, user) {
      this.token = token
      this.user = user
      localStorage.setItem('waimai_token', token)
      localStorage.setItem('waimai_user', JSON.stringify(user))
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('waimai_token')
      localStorage.removeItem('waimai_user')
    }
  }
})
