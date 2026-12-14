import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'
import { useAuthStore } from '../store/auth'

const api = axios.create({
  baseURL: '/api',
  timeout: 15000
})

// 请求拦截：自动携带 token
api.interceptors.request.use(config => {
  const token = localStorage.getItem('waimai_token')
  if (token) config.headers.Authorization = 'Bearer ' + token
  return config
})

// 清空登录态：localStorage 与 Pinia 必须同时清，否则 store 里还留着旧 token/用户信息
function clearLogin() {
  localStorage.removeItem('waimai_token')
  localStorage.removeItem('waimai_user')
  try {
    useAuthStore().logout()
  } catch (e) {
    // Pinia 尚未安装时忽略（正常流程不会走到这里）
  }
}

// 响应拦截：统一处理错误
api.interceptors.response.use(
  res => {
    const data = res.data
    if (data.code !== 200) {
      ElMessage.error(data.msg || '操作失败')
      return Promise.reject(new Error(data.msg))
    }
    return data
  },
  err => {
    if (err.response && err.response.status === 401) {
      clearLogin()
      ElMessage.warning('请先登录')
      if (router.currentRoute.value.path !== '/login') router.push('/login')
    } else if (err.response && err.response.status === 403) {
      ElMessage.error(err.response.data?.msg || '没有操作权限')
    } else if (err.response && err.response.data && err.response.data.msg) {
      ElMessage.error(err.response.data.msg)
    } else {
      ElMessage.error('网络异常，请检查后端服务是否启动')
    }
    return Promise.reject(err)
  }
)

export default api
