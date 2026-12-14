<template>
  <div class="page-container">
    <h2 class="page-title">🛒 我的购物车</h2>
    <div v-loading="loading">
    <el-empty v-if="!loading && !groups.length" description="购物车空空如也，去首页逛逛吧~">
      <el-button type="primary" round @click="$router.push('/')">去点餐</el-button>
    </el-empty>

    <div v-for="g in groups" :key="g.merchantId" class="group soft-card">
      <div class="group-head">
        <b>{{ g.shopName }}</b>
        <el-link type="primary" @click="$router.push('/shop/' + g.merchantId)">继续加菜</el-link>
      </div>
      <div v-for="item in g.items" :key="item.cartId" class="item">
        <div class="thumb">{{ dishEmoji(item.dishId) }}</div>
        <div class="mid">
          <div class="n" :class="{ off: item.status === 0 }">{{ item.name }} <el-tag v-if="item.status===0" size="small" type="info">已下架</el-tag></div>
          <span class="price">￥{{ item.price }}</span>
        </div>
        <div class="ops">
          <el-input-number :model-value="item.quantity" :min="0" size="small"
                           @change="q => changeQty(item, q)" />
          <el-button link type="danger" @click="remove(item.cartId)">删除</el-button>
        </div>
      </div>
      <div class="group-foot">
        <span>本店小计：<b class="price">￥{{ (+g.total).toFixed(2) }}</b></span>
        <el-button type="primary" round :disabled="g.items.every(i => i.status === 0)" @click="$router.push('/shop/' + g.merchantId)">去结算</el-button>
      </div>
    </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../../api'
import { dishEmoji } from '../../utils/dish'

const groups = ref([])
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const res = await api.get('/cart/list')
    groups.value = res.data
  } finally {
    loading.value = false
  }
  notifyCartChanged()
}

// 通知外层布局刷新购物车角标
function notifyCartChanged() {
  window.dispatchEvent(new CustomEvent('cart-changed'))
}

async function changeQty(item, q) {
  if (q === 0) return remove(item.cartId)
  await api.put(`/cart/${item.cartId}?quantity=${q}`)
  load()
}

async function remove(cartId) {
  try {
    await ElMessageBox.confirm('确定从购物车中删除该菜品吗？', '提示', { type: 'warning' })
  } catch {
    return   // 用户取消
  }
  await api.delete(`/cart/${cartId}`)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<style scoped>
.group { padding: 18px 20px; margin-bottom: 18px; }
.group-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.item { display: flex; align-items: center; gap: 14px; padding: 10px 0; border-bottom: 1px dashed #f0f0f0; }
.thumb {
  width: 52px; height: 52px; border-radius: 12px; background: var(--brand-light);
  display: flex; align-items: center; justify-content: center; font-size: 26px;
}
.mid { flex: 1; }
.mid .n.off { color: #c0c4cc; text-decoration: line-through; }
.ops { display: flex; align-items: center; gap: 12px; }
.group-foot { display: flex; justify-content: space-between; align-items: center; padding-top: 14px; }
</style>
