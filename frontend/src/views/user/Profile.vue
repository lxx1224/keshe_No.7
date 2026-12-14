<template>
  <div class="page-container" style="max-width: 640px">
    <h2 class="page-title">👤 个人中心</h2>
    <div class="soft-card" style="padding: 26px">
      <el-form :model="form" label-width="90px" size="large">
        <el-form-item label="头像">
          <el-avatar :size="64" style="background: var(--brand-gradient); font-size: 26px">
            {{ form.nickname?.[0] || '?' }}
          </el-avatar>
        </el-form-item>
        <el-form-item label="用户名"><el-input :model-value="auth.user?.username" disabled /></el-form-item>
        <el-form-item label="角色"><el-input :model-value="auth.roleText" disabled /></el-form-item>
        <el-form-item label="昵称"><el-input v-model="form.nickname" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="邮箱"><el-input v-model="form.email" /></el-form-item>
        <el-form-item label="账户余额" v-if="auth.role === 0">
          <b class="price" style="font-size: 20px">￥{{ balance }}</b>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" round :loading="saving" @click="save">保存资料</el-button>
          <el-button round @click="pwdDialog = true">修改密码</el-button>
        </el-form-item>
      </el-form>
    </div>

    <el-dialog v-model="pwdDialog" title="修改密码" width="420px">
      <el-form label-width="90px">
        <el-form-item label="原密码"><el-input v-model="pwd.oldPassword" type="password" show-password /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="pwd.newPassword" type="password" show-password /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialog = false">取消</el-button>
        <el-button type="primary" @click="changePwd">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import api from '../../api'
import { useAuthStore } from '../../store/auth'

const auth = useAuthStore()
const router = useRouter()
const form = reactive({
  nickname: auth.user?.nickname || '',
  phone: auth.user?.phone || '',
  email: auth.user?.email || ''
})
const pwd = reactive({ oldPassword: '', newPassword: '' })
const pwdDialog = ref(false)
const balance = ref(0)
const saving = ref(false)

onMounted(async () => {
  const res = await api.get('/user/info')
  balance.value = res.data.balance
  form.nickname = res.data.nickname
  form.phone = res.data.phone
  form.email = res.data.email
})

async function save() {
  if (!form.nickname || !form.nickname.trim()) { ElMessage.warning('昵称不能为空'); return }
  if (form.phone && !/^1[3-9]\d{9}$/.test(form.phone)) { ElMessage.warning('请填写正确的 11 位手机号'); return }
  if (form.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) { ElMessage.warning('邮箱格式不正确'); return }
  saving.value = true
  try {
    await api.put('/user/info', form)
    // 同步昵称、手机号、邮箱到本地登录态，避免顶栏信息与资料不一致
    auth.setLogin(auth.token, { ...auth.user, nickname: form.nickname, phone: form.phone, email: form.email })
    ElMessage.success('资料已更新')
  } finally {
    saving.value = false
  }
}

async function changePwd() {
  if (!pwd.oldPassword || !pwd.newPassword) { ElMessage.warning('请填写原密码与新密码'); return }
  if (pwd.newPassword.length < 6) { ElMessage.warning('新密码至少 6 位'); return }
  await api.put('/user/password', pwd)
  ElMessage.success('密码修改成功，请重新登录')
  pwdDialog.value = false
  auth.logout()
  router.push('/login')
}
</script>
