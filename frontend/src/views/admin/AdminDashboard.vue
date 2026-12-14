<template>
  <div v-if="stats">
    <el-row :gutter="16">
      <el-col :span="6" v-for="c in cards" :key="c.label">
        <div class="stat-card" :style="{ background: c.bg }">
          <div class="label">{{ c.label }}</div>
          <div class="num">{{ c.value }}</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" style="margin-top: 16px">
      <el-col :span="14">
        <div class="soft-card" style="padding: 18px">
          <h4 style="margin-bottom: 12px">💰 各商家营业额（元）</h4>
          <div ref="barRef" style="height: 320px"></div>
        </div>
      </el-col>
      <el-col :span="10">
        <div class="soft-card" style="padding: 18px">
          <h4 style="margin-bottom: 12px">🥇 商家订单量排行</h4>
          <div ref="pieRef" style="height: 320px"></div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, onUnmounted } from 'vue'
import echarts from '../../utils/echarts'
import api from '../../api'

const stats = ref(null)
const barRef = ref()
const pieRef = ref()
let barChart, pieChart

const cards = computed(() => [
  { label: '注册顾客', value: stats.value.userCount, bg: 'linear-gradient(135deg,#6a8dff,#4c6ef5)' },
  { label: '入驻商家', value: stats.value.merchantCount, bg: 'linear-gradient(135deg,#42d392,#2f9e6e)' },
  { label: '平台订单', value: stats.value.orderCount, bg: 'linear-gradient(135deg,#ff9a3d,#ff6d19)' },
  { label: '累计营业额', value: '￥' + (+stats.value.turnover || 0).toFixed(2), bg: 'linear-gradient(135deg,#f77062,#fe5196)' }
])

onMounted(async () => {
  const res = await api.get('/admin/stats')
  stats.value = res.data
  await nextTick()  // 等待 v-if 容器渲染完成后再初始化图表
  const ms = res.data.merchants

  barChart = echarts.init(barRef.value)
  barChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 60, right: 20, top: 20, bottom: 40 },
    xAxis: { type: 'category', data: ms.map(m => m.shop_name), axisLabel: { rotate: 20 } },
    yAxis: { type: 'value' },
    series: [{
      type: 'bar', data: ms.map(m => +m.turnover), barWidth: 40,
      itemStyle: { borderRadius: [8, 8, 0, 0], color: '#ff6d19' }
    }]
  })

  pieChart = echarts.init(pieRef.value)
  pieChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}：{c} 单 ({d}%)' },
    legend: { bottom: 0, itemWidth: 12, itemHeight: 12, textStyle: { fontSize: 12 } },
    series: [{
      type: 'pie',
      radius: ['35%', '56%'],
      center: ['50%', '43%'],
      avoidLabelOverlap: true,
      data: ms.map(m => ({ name: m.shop_name, value: +m.order_count })),
      label: { formatter: '{b}\n{c}单', fontSize: 12, lineHeight: 16 },
      labelLine: { length: 10, length2: 10 }
    }]
  })
  window.addEventListener('resize', resize)
})
function resize() {
  barChart?.resize()
  pieChart?.resize()
}
onUnmounted(() => {
  window.removeEventListener('resize', resize)
  barChart?.dispose()   // 组件卸载时销毁实例，避免内存泄漏
  pieChart?.dispose()
})
</script>

<style scoped>
.stat-card {
  border-radius: 14px; padding: 20px 22px; color: #fff;
  box-shadow: 0 6px 18px rgba(0,0,0,.12);
}
.stat-card .label { opacity: .85; font-size: 13px; }
.stat-card .num { font-size: 26px; font-weight: 800; margin-top: 6px; }
</style>
