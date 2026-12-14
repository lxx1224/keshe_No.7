<template>
  <div>
    <div class="flex" style="justify-content: space-between; margin-bottom: 16px">
      <h3>用户管理</h3>
      <el-input v-model="keyword" placeholder="搜索昵称/用户名/手机号" style="width: 280px" clearable
                @input="onSearch" />
    </div>
    <div class="soft-card" style="padding: 8px 16px">
      <el-table v-loading="loading" :data="list" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="username" label="用户名" width="140" />
        <el-table-column prop="nickname" label="昵称" width="140" />
        <el-table-column prop="phone" label="手机号" width="140" />
        <el-table-column label="角色" width="100">
          <template #default="{ row }">
            <el-tag :type="roleType(row.role)" size="small">
              {{ ['顾客', '商家', '管理员'][row.role] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="余额" width="110">
          <template #default="{ row }">￥{{ row.balance }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="注册时间" width="170" />
        <el-table-column label="状态">
          <template #default="{ row }">
            <el-switch :model-value="row.status === 1" :disabled="row.role === 2"
                       @change="v => toggle(row, v)" inline-prompt active-text="正常" inactive-text="禁用" />
          </template>
        </el-table-column>
      </el-table>
      <el-pagination style="margin-top: 14px; justify-content: flex-end"
                     layout="total, prev, pager, next" :total="total"
                     :page-size="size" v-model:current-page="page" @current-change="load" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import api from '../../api'

const list = ref([])
const page = ref(1)
const size = 10
const total = ref(0)
const keyword = ref('')
const loading = ref(false)
let timer = null

// 角色标签颜色：0 顾客（默认灰）/ 1 商家（警告）/ 2 管理员（危险）
const roleType = r => ['info', 'warning', 'danger'][r] || 'info'

// 搜索输入防抖，并回到第一页
function onSearch() {
  clearTimeout(timer)
  timer = setTimeout(() => {
    page.value = 1
    load()
  }, 300)
}

async function load() {
  loading.value = true
  try {
    const res = await api.get('/admin/users', {
      params: { page: page.value, size, keyword: keyword.value || undefined }
    })
    list.value = res.data.records
    total.value = Number(res.data.total)
  } finally {
    loading.value = false
  }
}

async function toggle(row, v) {
  await api.put(`/admin/users/${row.id}/status?status=${v ? 1 : 0}`)
  ElMessage.success(v ? '已启用' : '已禁用')
  load()
}

onMounted(load)
</script>
