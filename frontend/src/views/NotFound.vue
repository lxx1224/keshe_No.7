<template>
  <div class="not-found">
    <div class="code">404</div>
    <p class="tip">页面走丢了，没有找到你要访问的内容</p>
    <el-button type="primary" round size="large" @click="$router.push('/')">返回首页</el-button>
  </div>
</template>

<script setup>
// 404 兜底页：路由未匹配时展示，而不是静默跳回首页让用户困惑
</script>

<style scoped>
.not-found {
  min-height: 70vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
}
.code {
  font-size: 96px;
  font-weight: 800;
  background: var(--brand-gradient);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  line-height: 1;
}
.tip { color: #909399; margin-bottom: 8px; }
</style>
