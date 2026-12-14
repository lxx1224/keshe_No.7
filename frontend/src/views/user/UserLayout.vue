<template>
  <div>
    <header class="user-header">
      <div class="inner">
        <div class="brand" @click="$router.push('/')">
          <div class="logo">🍔</div>
          <span>乐享外卖</span>
        </div>
        <nav class="flex" style="gap: 4px">
          <span class="nav-link" :class="{ active: $route.path === '/' }" @click="$router.push('/')">首页</span>
          <span class="nav-link" :class="{ active: $route.path === '/orders' }" @click="$router.push('/orders')">我的订单</span>
          <span class="nav-link" :class="{ active: $route.path === '/address' }" @click="$router.push('/address')">地址管理</span>
        </nav>
        <div class="grow"></div>
        <el-badge :value="cartCount" :hidden="cartCount === 0" class="nav-link" @click="$router.push('/cart')">
          <el-icon :size="22"><ShoppingCart /></el-icon>
        </el-badge>
        <template v-if="auth.isLogin">
          <el-dropdown @command="onCommand">
            <span class="nav-link flex" style="gap:6px">
              <el-avatar :size="30" style="background: var(--brand-gradient)">{{ auth.user?.nickname?.[0] }}</el-avatar>
              {{ auth.user?.nickname }}
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
        <template v-else>
          <el-button type="primary" round @click="$router.push('/login')">登录 / 注册</el-button>
        </template>
      </div>
    </header>
    <router-view />
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../../store/auth'
import api from '../../api'

const auth = useAuthStore()
const router = useRouter()
const cartCount = ref(0)

function loadCartCount() {
  if (!auth.isLogin) {
    cartCount.value = 0
    return
  }
  api.get('/cart/list').then(res => {
    cartCount.value = (res.data || []).reduce((n, g) => n + g.items.reduce((m, i) => m + i.quantity, 0), 0)
  }).catch(() => {})
}
onMounted(() => {
  loadCartCount()
  // 子页面加购/改数量后派发该事件，刷新右上角购物车角标
  window.addEventListener('cart-changed', loadCartCount)
})
onUnmounted(() => window.removeEventListener('cart-changed', loadCartCount))

function onCommand(cmd) {
  if (cmd === 'logout') {
    auth.logout()
    router.push('/login')
  } else if (cmd === 'profile') {
    router.push('/profile')
  }
}
</script>
