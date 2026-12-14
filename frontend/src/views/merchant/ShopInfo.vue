<template>
  <div style="max-width: 640px">
    <h3 style="margin-bottom: 16px">店铺信息</h3>
    <div class="soft-card" style="padding: 26px" v-if="shop">
      <el-form :model="shop" label-width="90px" size="large">
        <el-form-item label="店铺LOGO">
          <div class="logo-preview">{{ shop.shopName?.[0] }}</div>
        </el-form-item>
        <el-form-item label="店铺名称"><el-input v-model="shop.shopName" /></el-form-item>
        <el-form-item label="主营分类"><el-input v-model="shop.category" /></el-form-item>
        <el-form-item label="店铺简介"><el-input v-model="shop.shopDesc" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="店铺地址"><el-input v-model="shop.address" /></el-form-item>
        <el-form-item label="联系电话"><el-input v-model="shop.phone" /></el-form-item>
        <el-form-item label="营业状态">
          <el-radio-group v-model="shop.status">
            <el-radio-button :value="1">营业中</el-radio-button>
            <el-radio-button :value="2">休息中</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" round @click="save">保存修改</el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import api from '../../api'

const shop = ref(null)

api.get('/merchant/shop').then(res => { shop.value = res.data }).catch(() => {})

async function save() {
  await api.put('/merchant/shop', shop.value)
  ElMessage.success('店铺信息已更新')
}
</script>

<style scoped>
.logo-preview {
  width: 72px; height: 72px; border-radius: 16px;
  background: var(--brand-gradient);
  color: #fff; font-size: 32px; font-weight: 700;
  display: flex; align-items: center; justify-content: center;
}
</style>
