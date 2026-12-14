<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand-big">
        <div class="logo">🍔</div>
        <h1>乐享外卖</h1>
        <p>想吃啥，都有</p>
      </div>
      <el-form :model="form" size="large" @keyup.enter="doLogin">
        <el-form-item>
          <el-input v-model="form.username" placeholder="用户名" :prefix-icon="User" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" type="password" placeholder="密码" show-password :prefix-icon="Lock" />
        </el-form-item>
        <el-button type="primary" size="large" style="width:100%" :loading="loading" round @click="doLogin">
          登 录
        </el-button>
        <div class="tips">
          还没有账号？<a class="text-brand" @click="$router.push('/register')">立即注册</a>
        </div>
      </el-form>
      <el-divider>演示账号</el-divider>
      <div class="demo-accounts">
        <el-tag type="warning" effect="plain" @click="fill('admin', 'admin123')">管理员 admin / admin123</el-tag>
        <el-tag type="success" effect="plain" @click="fill('merchant1', '123456')">商家 merchant1 / 123456</el-tag>
        <el-tag effect="plain" @click="fill('lixin', 'lixin123')">顾客 lixin / lixin123</el-tag>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import api from '../../api'
import { useAuthStore } from '../../store/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

function fill(u, p) {
  form.username = u
  form.password = p
}

async function doLogin() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const res = await api.post('/auth/login', form)
    auth.setLogin(res.data.token, res.data.user)
    ElMessage.success('登录成功，欢迎回来！')
    const role = res.data.user.role
    const redirect = route.query.redirect
    if (redirect) router.push(redirect)
    else router.push(role === 1 ? '/merchant' : role === 2 ? '/admin' : '/')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  background:
    radial-gradient(1200px 500px at 10% -10%, #ffe3d0 0%, transparent 60%),
    radial-gradient(1000px 500px at 110% 110%, #ffeede 0%, transparent 55%),
    linear-gradient(160deg, #fff8f2 0%, #ffece0 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}
.login-card {
  width: 420px;
  background: #fff;
  border-radius: 20px;
  padding: 40px 44px 28px;
  box-shadow: 0 16px 48px rgba(255,109,25,.14);
}
.brand-big { text-align: center; margin-bottom: 28px; }
.brand-big .logo {
  width: 64px; height: 64px; margin: 0 auto 12px;
  background: var(--brand-gradient);
  border-radius: 18px;
  display: flex; align-items: center; justify-content: center;
  font-size: 36px;
  box-shadow: 0 8px 20px rgba(255,109,25,.35);
}
.brand-big h1 { font-size: 26px; color: var(--brand); }
.brand-big p { color: #909399; font-size: 13px; margin-top: 4px; }
.tips { text-align: center; margin-top: 14px; font-size: 14px; color: #909399; }
.demo-accounts { display: flex; flex-wrap: wrap; gap: 8px; justify-content: center; }
.demo-accounts .el-tag { cursor: pointer; }
</style>
