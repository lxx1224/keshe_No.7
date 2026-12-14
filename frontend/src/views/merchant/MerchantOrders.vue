<template>
  <div>
    <el-tabs v-model="tab" @tab-change="load">
      <el-tab-pane label="全部" name="all" />
      <el-tab-pane label="待接单" name="1" />
      <el-tab-pane label="制作中" name="2" />
      <el-tab-pane label="配送中" name="3" />
      <el-tab-pane label="已完成" name="4" />
      <el-tab-pane label="已取消" name="5" />
    </el-tabs>

    <div v-loading="loading">
    <div v-for="o in orders" :key="o.id" class="soft-card" style="padding: 18px 20px; margin-bottom: 14px">
      <div class="flex" style="justify-content: space-between; margin-bottom: 10px">
        <div>
          <b>#{{ o.orderNo }}</b>
          <span style="color:#c0c4cc; font-size:12px; margin-left:12px">{{ o.createTime }}</span>
        </div>
        <el-tag :type="['warning','primary','primary','primary','success','info'][o.status]" round>
          {{ ['待支付','待接单','制作中','配送中','已完成','已取消'][o.status] }}
        </el-tag>
      </div>
      <div style="font-size: 13px; color: #606266; margin-bottom: 8px">
        <el-icon><User /></el-icon> {{ o.consignee }}（{{ o.consigneePhone }}）
        <el-icon style="margin-left: 14px"><Location /></el-icon> {{ o.deliveryAddress }}
        <span v-if="o.remark" style="color: #e6a23c; margin-left: 14px">备注：{{ o.remark }}</span>
      </div>
      <div class="line" v-for="i in o.items" :key="i.id">
        <span>{{ i.dishName }} × {{ i.quantity }}</span><span>￥{{ i.subtotal }}</span>
      </div>
      <div class="flex" style="justify-content: space-between; margin-top: 12px">
        <span>合计：<b class="price">￥{{ (+o.totalAmount).toFixed(2) }}</b></span>
        <div class="flex" style="gap: 8px">
          <el-button v-if="o.status === 1" type="primary" size="small" round @click="accept(o)">接 单</el-button>
          <el-button v-if="o.status === 2" type="success" size="small" round @click="deliver(o)">出餐，开始配送</el-button>
        </div>
      </div>
    </div>
    </div>
    <el-empty v-if="!loading && !orders.length" description="暂无订单" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import api from '../../api'

const tab = ref('all')
const orders = ref([])
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const params = tab.value === 'all' ? {} : { status: tab.value }
    const res = await api.get('/merchant/orders', { params })
    orders.value = res.data
  } finally {
    loading.value = false
  }
}

async function accept(o) {
  await api.post(`/merchant/orders/${o.id}/accept`)
  ElMessage.success('已接单，开始制作')
  load()
}

async function deliver(o) {
  await api.post(`/merchant/orders/${o.id}/deliver`)
  ElMessage.success('已出餐，等待用户确认收货')
  load()
}

onMounted(load)
</script>

<style scoped>
.line { display: flex; justify-content: space-between; font-size: 13px; color: #606266; padding: 3px 0; }
</style>
