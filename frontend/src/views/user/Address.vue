<template>
  <div class="page-container" style="max-width: 760px">
    <div class="flex" style="justify-content: space-between; margin-bottom: 16px">
      <h2 class="page-title" style="margin: 0">📍 收货地址</h2>
      <el-button type="primary" round @click="openAdd">+ 新增地址</el-button>
    </div>

    <div v-loading="loading">
    <div v-for="a in list" :key="a.id" class="addr-card soft-card">
      <div class="left">
        <div class="who">
          {{ a.consignee }} <b class="phone">{{ a.phone }}</b>
          <el-tag v-if="a.isDefault === 1" size="small" type="warning" effect="light" round>默认</el-tag>
        </div>
        <div class="detail">{{ a.detail }}</div>
      </div>
      <div class="ops">
        <el-button link type="primary" @click="openEdit(a)">编辑</el-button>
        <el-popconfirm title="确定删除该收货地址？" @confirm="del(a)">
          <template #reference><el-button link type="danger">删除</el-button></template>
        </el-popconfirm>
      </div>
    </div>
    </div>
    <el-empty v-if="!loading && !list.length" description="还没有收货地址，添加一个吧~" />

    <el-dialog v-model="dialog" :title="form.id ? '编辑地址' : '新增地址'" width="480px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="收货人"><el-input v-model="form.consignee" /></el-form-item>
        <el-form-item label="电话"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="详细地址"><el-input v-model="form.detail" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="设为默认"><el-switch v-model="form.isDefault" :active-value="1" :inactive-value="0" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import api from '../../api'

const list = ref([])
const dialog = ref(false)
const loading = ref(false)
const saving = ref(false)
const form = reactive({ id: null, consignee: '', phone: '', detail: '', isDefault: 0 })

async function load() {
  loading.value = true
  try {
    const res = await api.get('/address/list')
    list.value = res.data
  } finally {
    loading.value = false
  }
}

function openAdd() {
  Object.assign(form, { id: null, consignee: '', phone: '', detail: '', isDefault: 0 })
  dialog.value = true
}

function openEdit(a) {
  Object.assign(form, a)
  dialog.value = true
}

async function save() {
  if (!form.consignee || !form.consignee.trim()) { ElMessage.warning('请填写收货人姓名'); return }
  if (!/^1[3-9]\d{9}$/.test(form.phone || '')) { ElMessage.warning('请填写正确的 11 位手机号'); return }
  if (!form.detail || !form.detail.trim()) { ElMessage.warning('请填写详细地址'); return }
  saving.value = true
  try {
    if (form.id) await api.put('/address', form)
    else await api.post('/address', form)
    ElMessage.success('保存成功')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(a) {
  await api.delete(`/address/${a.id}`)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<style scoped>
.addr-card {
  display: flex; justify-content: space-between; align-items: center;
  padding: 18px 20px; margin-bottom: 12px;
}
.who { font-weight: 700; display: flex; gap: 8px; align-items: center; }
.phone { color: #909399; font-weight: 400; font-size: 13px; }
.detail { color: #606266; font-size: 13px; margin-top: 6px; }
</style>
