<template>
  <div>
    <div class="flex" style="justify-content: space-between; margin-bottom: 16px">
      <h3>菜品管理</h3>
      <el-button type="primary" round @click="openAdd">+ 新增菜品</el-button>
    </div>

    <div class="soft-card" style="padding: 8px 16px">
      <el-table v-loading="loading" :data="dishes" stripe>
        <el-table-column label="菜品" min-width="240">
          <template #default="{ row }">
            <div class="flex" style="gap: 10px">
              <div class="thumb">{{ emoji(row.id) }}</div>
              <div>
                <div style="font-weight: 600">{{ row.name }}</div>
                <div style="color:#909399; font-size:12px">{{ row.description }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="分类" width="130">
          <template #default="{ row }">{{ catName(row.categoryId) }}</template>
        </el-table-column>
        <el-table-column label="价格" width="100">
          <template #default="{ row }"><span class="price">￥{{ row.price }}</span></template>
        </el-table-column>
        <el-table-column prop="sales" label="销量" width="90" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-switch :model-value="row.status === 1" @change="v => toggle(row, v)"
                       inline-prompt active-text="在售" inactive-text="下架" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-popconfirm title="确定删除该菜品？" @confirm="del(row)">
              <template #reference><el-button link type="danger">删除</el-button></template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑菜品' : '新增菜品'" width="480px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="菜名"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.categoryId" style="width:100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="价格"><el-input-number v-model="form.price" :min="0.01" :precision="2" /></el-form-item>
        <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="2" /></el-form-item>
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
import { dishEmoji as emoji } from '../../utils/dish'

const dishes = ref([])
const categories = ref([])
const dialog = ref(false)
const loading = ref(false)
const saving = ref(false)
const form = reactive({ id: null, name: '', categoryId: null, price: 1, description: '' })

const catName = id => categories.value.find(c => c.id === id)?.name || '—'

async function load() {
  loading.value = true
  try {
    const [d, c] = await Promise.all([api.get('/merchant/dishes'), api.get('/merchant/categories')])
    dishes.value = d.data
    categories.value = c.data
  } finally {
    loading.value = false
  }
}

function openAdd() {
  Object.assign(form, { id: null, name: '', categoryId: categories.value[0]?.id, price: 1, description: '' })
  dialog.value = true
}

function openEdit(row) {
  Object.assign(form, row)
  dialog.value = true
}

async function save() {
  if (!form.name) { ElMessage.warning('请填写菜名'); return }
  if (!form.price || form.price <= 0) { ElMessage.warning('价格必须大于 0'); return }
  if (!form.categoryId) { ElMessage.warning('请选择分类'); return }
  saving.value = true
  try {
    if (form.id) await api.put('/merchant/dishes', form)
    else await api.post('/merchant/dishes', form)
    ElMessage.success('保存成功')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggle(row, v) {
  await api.put('/merchant/dishes', { ...row, status: v ? 1 : 0 })
  ElMessage.success(v ? '已上架' : '已下架（对应购物车项已自动清除）')
  load()
}

async function del(row) {
  await api.delete(`/merchant/dishes/${row.id}`)
  ElMessage.success('操作成功（有历史订单的菜品会保留为下架）')
  load()
}

onMounted(load)
</script>

<style scoped>
.thumb {
  width: 44px; height: 44px; border-radius: 10px; background: var(--brand-light);
  display: flex; align-items: center; justify-content: center; font-size: 22px; flex-shrink: 0;
}
</style>
