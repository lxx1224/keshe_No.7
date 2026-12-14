<template>
  <div>
    <h3 style="margin-bottom: 16px">订单总览</h3>
    <div class="soft-card" style="padding: 8px 16px">
      <div class="flex" style="justify-content: space-between; margin-bottom: 8px">
        <el-radio-group v-model="statusFilter" @change="reset">
          <el-radio-button :value="''">全部</el-radio-button>
          <el-radio-button :value="0">待支付</el-radio-button>
          <el-radio-button :value="1">待接单</el-radio-button>
          <el-radio-button :value="2">制作中</el-radio-button>
          <el-radio-button :value="3">配送中</el-radio-button>
          <el-radio-button :value="4">已完成</el-radio-button>
          <el-radio-button :value="5">已取消</el-radio-button>
        </el-radio-group>
      </div>
      <el-table v-loading="loading" :data="list" stripe>
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="order-expand">
              <div class="expand-meta">
                <span><b>收货人：</b>{{ row.consignee }}（{{ row.consigneePhone }}）</span>
                <span><b>配送地址：</b>{{ row.deliveryAddress }}</span>
                <span v-if="row.remark"><b>备注：</b>{{ row.remark }}</span>
                <span v-if="row.payTime"><b>支付时间：</b>{{ row.payTime }}</span>
                <span v-if="row.finishTime"><b>完成时间：</b>{{ row.finishTime }}</span>
              </div>
              <div class="expand-items" v-if="row.items && row.items.length">
                <span v-for="it in row.items" :key="it.id" class="expand-chip">
                  {{ it.dishName }} × {{ it.quantity }}（￥{{ it.subtotal }}）
                </span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="orderNo" label="订单号" width="190" />
        <el-table-column label="店铺" width="140">
          <template #default="{ row }">{{ row.shopName || row.merchantId }}</template>
        </el-table-column>
        <el-table-column prop="consignee" label="收货人" width="100" />
        <el-table-column label="金额" width="100">
          <template #default="{ row }"><span class="price">￥{{ row.totalAmount }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="95">
          <template #default="{ row }">
            <el-tag :type="['warning','primary','primary','primary','success','info'][row.status]" size="small">
              {{ ['待支付','待接单','制作中','配送中','已完成','已取消'][row.status] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="支付方式" width="95">
          <template #default="{ row }">{{ ['—','余额','微信','支付宝'][row.payMethod ?? 0] }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="下单时间" min-width="165" />
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openLogs(row)">日志</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination style="margin-top: 14px; justify-content: flex-end"
                     layout="total, prev, pager, next" :total="total"
                     :page-size="size" v-model:current-page="page" @current-change="load" />
    </div>

    <el-dialog v-model="logsVisible" :title="`订单状态日志（${activeOrderNo}）`" width="560px">
      <el-timeline v-if="logs.length">
        <el-timeline-item v-for="l in logs" :key="l.id" :timestamp="l.createTime" placement="top"
                          :type="l.toStatus === 4 ? 'success' : l.toStatus === 5 ? 'info' : 'primary'">
          <div class="log-title">
            <span>{{ l.fromStatus == null ? '新建' : statusText(l.fromStatus) }} → <b>{{ statusText(l.toStatus) }}</b></span>
            <el-tag v-if="l.operatorRole != null" size="small" effect="plain"
                    :type="['info', 'warning', 'danger'][l.operatorRole] || 'info'">
              {{ ['顾客', '商家', '管理员/系统'][l.operatorRole] || '系统' }}
            </el-tag>
          </div>
          <div class="log-remark">{{ l.remark }}</div>
        </el-timeline-item>
      </el-timeline>
      <el-empty v-else description="暂无日志" />
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'

const list = ref([])
const page = ref(1)
const size = 10
const total = ref(0)
const loading = ref(false)
const statusFilter = ref('')
const logsVisible = ref(false)
const logs = ref([])
const activeOrderNo = ref('')

const statusText = (s) => ['待支付', '待接单', '制作中', '配送中', '已完成', '已取消'][s] ?? '—'

async function openLogs(row) {
  activeOrderNo.value = row.orderNo
  logs.value = (await api.get(`/admin/orders/${row.id}/logs`)).data || []
  logsVisible.value = true
}

function reset() {
  page.value = 1
  load()
}

async function load() {
  loading.value = true
  try {
    const params = { page: page.value, size }
    if (statusFilter.value !== '') params.status = statusFilter.value
    const res = await api.get('/admin/orders', { params })
    list.value = res.data.records
    total.value = Number(res.data.total)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.log-title { display: flex; align-items: center; gap: 10px; }
.log-remark { color: #909399; font-size: 12px; margin-top: 4px; }
.order-expand { padding: 10px 24px; background: #fafafa; font-size: 13px; color: #606266; }
.expand-meta { display: flex; flex-wrap: wrap; gap: 18px; margin-bottom: 8px; }
.expand-items { display: flex; flex-wrap: wrap; gap: 8px; }
.expand-chip { background: #fff3ea; color: #ff6d19; padding: 3px 10px; border-radius: 999px; font-size: 12px; }
</style>
