<template>
  <div class="page-container" style="max-width: 900px">
    <h2 class="page-title">📋 我的订单</h2>
    <el-tabs v-model="statusTab" @tab-change="load">
      <el-tab-pane label="全部" name="all" />
      <el-tab-pane label="待支付" name="0" />
      <el-tab-pane label="待接单" name="1" />
      <el-tab-pane label="制作中" name="2" />
      <el-tab-pane label="配送中" name="3" />
      <el-tab-pane label="已完成" name="4" />
      <el-tab-pane label="已取消" name="5" />
    </el-tabs>

    <div v-loading="loading">
    <div v-for="o in orders" :key="o.id" class="order-card soft-card">
      <div class="head">
        <div>
          <b>{{ o.shopName }}</b>
          <span class="order-no">{{ o.orderNo }}</span>
        </div>
        <el-tag :type="statusType(o.status)" effect="light" round>{{ statusText(o.status) }}</el-tag>
      </div>
      <div class="items">
        <div v-for="i in o.items" :key="i.id" class="line">
          <span>{{ i.dishName }} × {{ i.quantity }}</span>
          <span>￥{{ i.subtotal }}</span>
        </div>
      </div>
      <div class="foot">
        <div class="meta">
          <span>{{ o.createTime }}</span>
          <span v-if="o.payTime">支付：{{ o.payTime }}</span>
          <span v-if="o.finishTime">完成：{{ o.finishTime }}</span>
          <span v-if="o.remark">备注：{{ o.remark }}</span>
        </div>
        <div class="flex" style="gap: 8px">
          <span class="price">￥{{ (+o.totalAmount).toFixed(2) }}</span>
          <template v-if="o.status === 0">
            <el-button size="small" round @click="cancel(o)">取消订单</el-button>
            <el-button size="small" type="primary" round @click="pay(o)">去支付</el-button>
          </template>
          <el-button v-if="o.status === 1" size="small" round @click="cancel(o)">取消订单</el-button>
          <el-button v-if="o.status === 3" size="small" type="primary" round @click="confirm(o)">确认收货</el-button>
          <el-button v-if="o.status === 4 && !o.reviewed" size="small" round @click="openReview(o)">评价</el-button>
        </div>
      </div>
    </div>
    </div>
    <el-empty v-if="!loading && !orders.length" description="暂无订单" />

    <!-- 支付弹窗 -->
    <el-dialog v-model="payDialog" title="订单支付（模拟）" width="420px">
      <div style="margin-bottom: 14px">
        应付金额：<b class="price" style="font-size: 22px">￥{{ payingOrder && (+payingOrder.totalAmount).toFixed(2) }}</b>
      </div>
      <el-radio-group v-model="payMethod" style="width:100%">
        <el-radio :value="1" border style="width:100%;margin-bottom:10px">账户余额支付</el-radio>
        <el-radio :value="2" border style="width:100%;margin-bottom:10px">微信支付（模拟）</el-radio>
        <el-radio :value="3" border style="width:100%">支付宝（模拟）</el-radio>
      </el-radio-group>
      <template #footer>
        <el-button @click="payDialog = false">取消</el-button>
        <el-button type="primary" :loading="paying" @click="doPay">确认支付</el-button>
      </template>
    </el-dialog>

    <!-- 评价弹窗 -->
    <el-dialog v-model="reviewDialog" title="评价本单" width="460px">
      <div style="margin-bottom:12px">商家：<b>{{ reviewingOrder?.shopName }}</b></div>
      <el-rate v-model="reviewForm.rating" :texts="['很差','较差','一般','满意','超赞']" show-text />
      <el-input v-model="reviewForm.content" type="textarea" :rows="3" placeholder="说说你的用餐体验吧~"
                style="margin-top:14px" />
      <template #footer>
        <el-button @click="reviewDialog = false">取消</el-button>
        <el-button type="primary" :loading="reviewing" @click="doReview">提交评价</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../../api'

const statusTab = ref('all')
const orders = ref([])
const loading = ref(false)
const payDialog = ref(false)
const payingOrder = ref(null)
const payMethod = ref(2)
const paying = ref(false)
const reviewDialog = ref(false)
const reviewingOrder = ref(null)
const reviewing = ref(false)
const reviewForm = reactive({ rating: 5, content: '' })

const statusText = s => ['待支付', '待接单', '制作中', '配送中', '已完成', '已取消'][s]
const statusType = s => ['warning', 'primary', 'primary', 'primary', 'success', 'info'][s]

async function load() {
  loading.value = true
  try {
    const params = statusTab.value === 'all' ? {} : { status: statusTab.value }
    const res = await api.get('/order/my', { params })
    orders.value = res.data
  } finally {
    loading.value = false
  }
}

function pay(o) {
  payingOrder.value = o
  payMethod.value = 2
  payDialog.value = true
}

async function doPay() {
  paying.value = true
  try {
    await api.post(`/order/${payingOrder.value.id}/pay`, { payMethod: payMethod.value })
    ElMessage.success('支付成功，商家马上接单')
    payDialog.value = false
    load()
  } finally {
    paying.value = false
  }
}

async function cancel(o) {
  const tip = o.status === 1 && o.payMethod === 1
    ? '确定取消该订单吗？已支付的账户余额将自动原路退回。'
    : '确定取消该订单吗？'
  try {
    await ElMessageBox.confirm(tip, '取消订单', { type: 'warning' })
  } catch {
    return
  }
  await api.post(`/order/${o.id}/cancel`)
  ElMessage.success(o.status === 1 && o.payMethod === 1 ? '订单已取消，余额已原路退回' : '订单已取消')
  load()
}

async function confirm(o) {
  await api.post(`/order/${o.id}/confirm`)
  ElMessage.success('感谢确认，祝您用餐愉快')
  load()
}

function openReview(o) {
  reviewingOrder.value = o
  reviewForm.rating = 5
  reviewForm.content = ''
  reviewDialog.value = true
}

async function doReview() {
  reviewing.value = true
  try {
    await api.post(`/order/${reviewingOrder.value.id}/review`, reviewForm)
    ElMessage.success('评价成功，感谢反馈')
    reviewDialog.value = false
    load()
  } finally {
    reviewing.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.order-card { padding: 18px 20px; margin-bottom: 16px; }
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.order-no { color: #c0c4cc; font-size: 12px; margin-left: 12px; }
.items { border-top: 1px dashed #f0f0f0; border-bottom: 1px dashed #f0f0f0; padding: 8px 0; }
.line { display: flex; justify-content: space-between; font-size: 13px; color: #606266; padding: 3px 0; }
.foot { display: flex; justify-content: space-between; align-items: center; padding-top: 12px; }
.meta { display: flex; flex-direction: column; gap: 4px; color: #c0c4cc; font-size: 12px; }
</style>
