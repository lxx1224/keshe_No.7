<template>
  <div v-loading="loading">
    <div class="flex" style="justify-content: space-between; margin-bottom: 14px">
      <h3>经营概况</h3>
      <div class="flex" style="gap: 8px">
        <span style="color: #909399; font-size: 13px">月度统计（存储过程）：</span>
        <el-date-picker v-model="month" type="month" value-format="YYYY-MM"
                        :clearable="false" style="width: 150px" @change="load" />
      </div>
    </div>
    <div v-if="stats">
    <el-row :gutter="16">
      <el-col :span="6">
        <div class="stat-card" style="background: linear-gradient(135deg,#ff9a3d,#ff6d19)">
          <div class="label">今日订单</div>
          <div class="num">{{ stats.today?.orderCount || 0 }}</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card" style="background: linear-gradient(135deg,#42d392,#2f9e6e)">
          <div class="label">今日营业额</div>
          <div class="num">￥{{ (+stats.today?.turnover || 0).toFixed(2) }}</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card" style="background: linear-gradient(135deg,#6a8dff,#4c6ef5)">
          <div class="label">待接单 / 制作中</div>
          <div class="num">{{ stats.pending }} / {{ stats.making }}</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card" style="background: linear-gradient(135deg,#f77062,#fe5196)">
          <div class="label">{{ stats.selectedMonth || month }} 营业额</div>
          <div class="num">￥{{ (+stats.monthSales?.total_amount || 0).toFixed(2) }}</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" style="margin-top: 16px">
      <el-col :span="14">
        <div class="soft-card" style="padding: 18px">
          <h4 style="margin-bottom: 12px">📊 菜品销量 Top5</h4>
          <div ref="barRef" style="height: 300px"></div>
        </div>
      </el-col>
      <el-col :span="10">
        <div class="soft-card" style="padding: 18px">
          <h4 style="margin-bottom: 12px">🏆 菜品销量排行</h4>
          <div v-for="(d, i) in stats.topDishes" :key="i" class="rank-item">
            <el-tag :type="i === 0 ? 'danger' : i === 1 ? 'warning' : 'info'" size="small" round>{{ i + 1 }}</el-tag>
            <span class="n">{{ d.name }}</span>
            <span class="s">已售 {{ d.sales }} 份</span>
          </div>
          <div style="margin-top: 16px; color: #909399; font-size: 13px">
            在售菜品共 <b class="text-brand">{{ stats.dishCount }}</b> 个 ·
            当月订单 <b class="text-brand">{{ stats.monthSales?.order_count || 0 }}</b> 单（已完成
            <b class="text-brand">{{ stats.monthSales?.finished_count || 0 }}</b> 单）
          </div>
        </div>
      </el-col>
    </el-row>
    </div>
  </div>
</template>

<script setup>
import { ref, nextTick, onMounted, onUnmounted } from 'vue'
import echarts from '../../utils/echarts'
import api from '../../api'

const now = new Date()
const month = ref(`${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`)
const loading = ref(false)
const stats = ref(null)
const barRef = ref()
let chart = null

async function load() {
  loading.value = true
  try {
    const res = await api.get('/merchant/stats', { params: { month: month.value } })
    stats.value = res.data
    await nextTick()  // 等待 v-if 容器渲染完成后再初始化图表
    if (!chart) chart = echarts.init(barRef.value)
    chart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 40, right: 20, top: 20, bottom: 30 },
      xAxis: { type: 'category', data: res.data.topDishes.map(d => d.name) },
      yAxis: { type: 'value' },
      series: [{
        type: 'bar',
        data: res.data.topDishes.map(d => d.sales),
        barWidth: 36,
        itemStyle: {
          borderRadius: [8, 8, 0, 0],
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: '#ff9a3d' }, { offset: 1, color: '#ff6d19' }
          ])
        }
      }]
    })
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  load()
  window.addEventListener('resize', resize)
})
function resize() { chart && chart.resize() }
onUnmounted(() => {
  window.removeEventListener('resize', resize)
  chart && chart.dispose()   // 组件卸载时销毁实例，避免内存泄漏
})
</script>

<style scoped>
.stat-card {
  border-radius: 14px; padding: 20px 22px; color: #fff;
  box-shadow: 0 6px 18px rgba(0,0,0,.12);
}
.stat-card .label { opacity: .85; font-size: 13px; }
.stat-card .num { font-size: 28px; font-weight: 800; margin-top: 6px; }
.rank-item { display: flex; align-items: center; gap: 10px; padding: 8px 0; }
.rank-item .n { flex: 1; }
.rank-item .s { color: #909399; font-size: 13px; }
</style>
