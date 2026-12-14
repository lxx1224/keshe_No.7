<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand-big">
        <div class="logo">🍔</div>
        <h1>注册账号</h1>
        <p>加入乐享外卖，开启美味生活</p>
      </div>
      <el-form :model="form" :rules="rules" ref="formRef" size="large">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名（至少3个字符）" :prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="nickname">
          <el-input v-model="form.nickname" placeholder="昵称" :prefix-icon="Postcard" />
        </el-form-item>
        <el-form-item prop="phone">
          <el-input v-model="form.phone" placeholder="手机号（选填）" :prefix-icon="Iphone" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="密码（至少6位）" show-password :prefix-icon="Lock" />
        </el-form-item>
        <el-form-item prop="checkPassword">
          <el-input v-model="form.checkPassword" type="password" placeholder="确认密码" show-password :prefix-icon="Lock" />
        </el-form-item>
        <el-button type="primary" size="large" style="width:100%" :loading="loading" round @click="doRegister">
          注 册
        </el-button>
        <div class="tips">
          已有账号？<a class="text-brand" @click="$router.push('/login')">去登录</a>
        </div>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Iphone, Postcard } from '@element-plus/icons-vue'
import api from '../../api'

const router = useRouter()
const formRef = ref()
const loading = ref(false)
const form = reactive({ username: '', nickname: '', phone: '', password: '', checkPassword: '' })

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, message: '用户名至少3个字符', trigger: 'blur' }
  ],
  phone: [
    {
      validator: (rule, value, cb) =>
        !value || /^1[3-9]\d{9}$/.test(value) ? cb() : cb(new Error('请输入正确的11位手机号')),
      trigger: 'blur'
    }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码至少6位', trigger: 'blur' }
  ],
  checkPassword: [
    {
      validator: (rule, value, cb) =>
        value === form.password ? cb() : cb(new Error('两次输入的密码不一致')),
      trigger: 'blur'
    }
  ]
}

async function doRegister() {
  try {
    await formRef.value.validate()
  } catch {
    return   // 表单校验未通过，交由 el-form 自己提示
  }
  loading.value = true
  try {
    await api.post('/auth/register', {
      username: form.username,
      password: form.password,
      nickname: form.nickname,
      phone: form.phone
    })
    ElMessage.success('注册成功，请登录')
    router.push('/login')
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
  padding: 36px 44px 28px;
  box-shadow: 0 16px 48px rgba(255,109,25,.14);
}
.brand-big { text-align: center; margin-bottom: 24px; }
.brand-big .logo {
  width: 60px; height: 60px; margin: 0 auto 12px;
  background: var(--brand-gradient);
  border-radius: 16px;
  display: flex; align-items: center; justify-content: center;
  font-size: 32px;
  box-shadow: 0 8px 20px rgba(255,109,25,.35);
}
.brand-big h1 { font-size: 24px; color: var(--brand); }
.brand-big p { color: #909399; font-size: 13px; margin-top: 4px; }
.tips { text-align: center; margin-top: 14px; font-size: 14px; color: #909399; }
</style>
