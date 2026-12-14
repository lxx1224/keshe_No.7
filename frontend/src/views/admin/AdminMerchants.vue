<template>
  <div>
    <div class="flex" style="justify-content: space-between; margin-bottom: 16px">
      <h3>商家管理</h3>
      <el-input v-model="keyword" placeholder="搜索店铺名/分类" style="width: 280px" clearable @input="onSearch" />
    </div>
    <div class="soft-card" style="padding: 8px 16px">
      <el-table v-loading="loading" :data="list" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="shopName" label="店铺名称" min-width="160" />
        <el-table-column prop="username" label="账号" width="120" />
        <el-table-column prop="category" label="分类" width="110" />
        <el-table-column prop="address" label="地址" min-width="200" show-overflow-tooltip />
        <el-table-column label="评分" width="90">
          <template #default="{ row }">⭐ {{ row.rating }}</template>
        </el-table-column>
        <el-table-column label="营业状态" width="120">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : row.status === 2 ? 'warning' : 'danger'" size="small">
              {{ ['已关闭', '营业中', '休息中'][row.status] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="账号状态" width="110">
          <template #default="{ row }">
            <el-switch :model-value="row.accountStatus === 1" @change="v => toggleAccount(row, v)"
                       inline-prompt active-text="正常" inactive-text="禁用" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button v-if="row.status !== 0" link type="danger" @click="closeShop(row)">下架店铺</el-button>
            <el-button v-else link type="success" @click="reopenShop(row)">恢复营业</el-button>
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
    const res = await api.get('/admin/merchants', {
      params: { page: page.value, size, keyword: keyword.value || undefined }
    })
    list.value = res.data.records
    total.value = Number(res.data.total)
  } finally {
    loading.value = false
  }
}

async function toggleAccount(row, v) {
  await api.put(`/admin/merchants/${row.id}/account-status?status=${v ? 1 : 0}`)
  ElMessage.success(v ? '账号已启用' : '账号已禁用')
  load()
}

async function closeShop(row) {
  await api.put(`/admin/merchants/${row.id}/status?status=0`)
  ElMessage.success('店铺已下架')
  load()
}

async function reopenShop(row) {
  await api.put(`/admin/merchants/${row.id}/status?status=1`)
  ElMessage.success('店铺已恢复营业')
  load()
}

onMounted(load)
</script>
