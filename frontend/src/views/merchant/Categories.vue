<template>
  <div style="max-width: 640px">
    <div class="flex" style="justify-content: space-between; margin-bottom: 16px">
      <h3>分类管理</h3>
      <el-button type="primary" round @click="openAdd">+ 新增分类</el-button>
    </div>
    <div class="soft-card" style="padding: 10px 16px">
      <el-table :data="list" stripe>
        <el-table-column prop="name" label="分类名称" />
        <el-table-column prop="sort" label="排序" width="90" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '显示' : '隐藏' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-popconfirm title="确定删除该分类？" @confirm="del(row)">
              <template #reference><el-button link type="danger">删除</el-button></template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑分类' : '新增分类'" width="420px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.sort" :min="0" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="显示" inactive-text="隐藏" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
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
const form = reactive({ id: null, name: '', sort: 0, status: 1 })

async function load() {
  const res = await api.get('/merchant/categories')
  list.value = res.data
}

function openAdd() {
  // 排序号取现有最大值 +1，避免删除后重号
  const maxSort = list.value.reduce((n, c) => Math.max(n, c.sort || 0), 0)
  Object.assign(form, { id: null, name: '', sort: maxSort + 1, status: 1 })
  dialog.value = true
}
function openEdit(row) { Object.assign(form, row); dialog.value = true }

async function save() {
  if (!form.name) { ElMessage.warning('请输入分类名称'); return }
  if (form.id) await api.put('/merchant/categories', form)
  else await api.post('/merchant/categories', form)
  ElMessage.success('保存成功')
  dialog.value = false
  load()
}

async function del(row) {
  try {
    await api.delete(`/merchant/categories/${row.id}`)
  } catch (e) {
    // 分类下还有菜品时数据库外键会拒绝删除，这里给出可操作的提示
    if (e?.response?.data?.msg?.includes('引用')) {
      ElMessage.warning('该分类下还有菜品，请先移除或改挂到其他分类后再删除')
      return
    }
    throw e
  }
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
