import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../store/auth'

const routes = [
  { path: '/login', component: () => import('../views/user/Login.vue'), meta: { public: true } },
  { path: '/register', component: () => import('../views/user/Register.vue'), meta: { public: true } },
  {
    path: '/',
    component: () => import('../views/user/UserLayout.vue'),
    children: [
      { path: '', component: () => import('../views/user/Home.vue') },
      { path: 'shop/:id', component: () => import('../views/user/Shop.vue') },
      { path: 'cart', component: () => import('../views/user/CartView.vue') },
      { path: 'address', component: () => import('../views/user/Address.vue') },
      { path: 'orders', component: () => import('../views/user/Orders.vue') },
      { path: 'profile', component: () => import('../views/user/Profile.vue') }
    ]
  },
  {
    path: '/merchant',
    component: () => import('../views/merchant/MerchantLayout.vue'),
    meta: { role: 1 },
    children: [
      { path: '', component: () => import('../views/merchant/Dashboard.vue') },
      { path: 'orders', component: () => import('../views/merchant/MerchantOrders.vue') },
      { path: 'dishes', component: () => import('../views/merchant/Dishes.vue') },
      { path: 'categories', component: () => import('../views/merchant/Categories.vue') },
      { path: 'shop', component: () => import('../views/merchant/ShopInfo.vue') }
    ]
  },
  {
    path: '/admin',
    component: () => import('../views/merchant/MerchantLayout.vue'),
    meta: { role: 2 },
    children: [
      { path: '', component: () => import('../views/admin/AdminDashboard.vue') },
      { path: 'users', component: () => import('../views/admin/AdminUsers.vue') },
      { path: 'merchants', component: () => import('../views/admin/AdminMerchants.vue') },
      { path: 'orders', component: () => import('../views/admin/AdminOrders.vue') }
    ]
  },
  { path: '/:pathMatch(.*)*', component: () => import('../views/NotFound.vue'), meta: { public: true } }
]

const router = createRouter({ history: createWebHistory(), routes })

// 路由守卫：登录 + 角色校验
router.beforeEach(to => {
  const auth = useAuthStore()
  if (to.meta.public) return true
  if (!auth.isLogin) return { path: '/login', query: { redirect: to.fullPath } }
  const needRole = to.matched.find(r => r.meta.role !== undefined)?.meta.role
  if (needRole !== undefined && auth.role !== needRole) {
    return auth.role === 1 ? '/merchant' : auth.role === 2 ? '/admin' : '/'
  }
  return true
})

export default router
