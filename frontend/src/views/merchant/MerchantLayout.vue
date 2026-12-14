<template>
  <el-container style="height: 100vh">
    <el-aside width="220px" class="aside">
      <div class="brand-side" @click="$router.push(homePath)">
        <div class="logo">🍔</div>
        <div>
          <div class="name">乐享外卖</div>
          <div class="sub">{{ auth.role === 2 ? '管理员控制台' : '商家工作台' }}</div>
        </div>
      </div>
      <el-menu :default-active="$route.path" router background-color="#001529"
               text-color="rgba(255,255,255,.65)" active-text-color="#ffffff">
        <template v-if="auth.role === 1">
          <el-menu-item index="/merchant"><el-icon><DataBoard /></el-icon>经营看板</el-menu-item>
          <el-menu-item index="/merchant/orders"><el-icon><List /></el-icon>订单处理</el-menu-item>
          <el-menu-item index="/merchant/dishes"><el-icon><Food /></el-icon>菜品管理</el-menu-item>
          <el-menu-item index="/merchant/categories"><el-icon><Menu /></el-icon>分类管理</el-menu-item>
          <el-menu-item index="/merchant/shop"><el-icon><Shop /></el-icon>店铺信息</el-menu-item>
        </template>
        <template v-else>
          <el-menu-item index="/admin"><el-icon><DataBoard /></el-icon>平台总览</el-menu-item>
          <el-menu-item index="/admin/users"><el-icon><User /></el-icon>用户管理</el-menu-item>
          <el-menu-item index="/admin/merchants"><el-icon><Shop /></el-icon>商家管理</el-menu-item>
          <el-menu-item index="/admin/orders"><el-icon><List /></el-icon>订单总览</el-menu-item>
        </template>
      </el-menu>
      <div class="aside-bottom">
        <el-button link style="color: rgba(255,255,255,.65)" @click="exit">
          <el-icon><SwitchButton /></el-icon>&nbsp;退出登录
        </el-button>
      </div>
    </el-aside>
    <el-container>
      <el-header class="topbar">
        <b>{{ pageTitle }}</b>
        <div class="flex" style="gap: 8px">
          <el-avatar :size="32" style="background: var(--brand-gradient)">{{ auth.user?.nickname?.[0] }}</el-avatar>
          <span>{{ auth.user?.nickname }}</span>
        </div>
      </el-header>
      <el-main style="background: #f5f6f8; padding: 20px">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../../store/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const titles = {
  '/merchant': '经营看板', '/merchant/orders': '订单处理', '/merchant/dishes': '菜品管理',
  '/merchant/categories': '分类管理', '/merchant/shop': '店铺信息',
  '/admin': '平台总览', '/admin/users': '用户管理', '/admin/merchants': '商家管理', '/admin/orders': '订单总览'
}
const pageTitle = computed(() => titles[route.path] || '')
// 只有商家(1)进商家工作台，其余（管理员 2、异常角色）一律回管理员控制台，避免 role=0 被误推进 /merchant
const homePath = computed(() => (auth.role === 1 ? '/merchant' : '/admin'))

function exit() {
  auth.logout()
  router.push('/login')
}
</script>

<style scoped>
.aside { background: #001529; display: flex; flex-direction: column; }
.brand-side {
  display: flex; gap: 10px; align-items: center;
  padding: 20px 18px; cursor: pointer;
}
.brand-side .logo {
  width: 40px; height: 40px; background: var(--brand-gradient);
  border-radius: 10px; display: flex; align-items: center; justify-content: center;
  font-size: 22px;
}
.brand-side .name { color: #fff; font-weight: 700; font-size: 16px; }
.brand-side .sub { color: rgba(255,255,255,.45); font-size: 12px; }
.el-menu { flex: 1; border-top: 1px solid rgba(255,255,255,.08); }
.el-menu-item.is-active { background: var(--brand) !important; }
.aside-bottom { padding: 16px; text-align: center; }
.topbar {
  background: #fff; display: flex; align-items: center; justify-content: space-between;
  box-shadow: 0 1px 4px rgba(0,0,0,.05);
}
</style>
