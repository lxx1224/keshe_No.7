<template>
  <div class="page-container" v-if="merchant">
    <!-- 店铺头部 -->
    <div class="shop-header soft-card">
      <div class="shop-logo" :style="{ background: logoBg }">{{ merchant.shopName?.[0] }}</div>
      <div class="info">
        <h2>{{ merchant.shopName }} <el-tag effect="plain" round>{{ merchant.category }}</el-tag></h2>
        <p class="desc">{{ merchant.shopDesc }}</p>
        <div class="meta">
          <span>⭐ {{ merchant.rating }} 分</span>
          <span>📍 {{ merchant.address }}</span>
          <span :style="{ color: merchant.status === 1 ? '#2f9e6e' : '#909399' }">
            {{ merchant.status === 1 ? '营业中' : '休息中' }}
          </span>
        </div>
      </div>
    </div>

    <!-- 标签页切换：点餐 / 顾客评价 -->
    <el-tabs v-model="activeTab" class="shop-tabs">
      <el-tab-pane label="点餐" name="menu" />
      <el-tab-pane :label="`顾客评价 (${reviews.length})`" name="reviews" />
    </el-tabs>

    <el-row v-show="activeTab === 'menu'" :gutter="18">
      <!-- 分类 -->
      <el-col :span="5">
        <div class="cat-list soft-card">
          <div v-for="c in categories" :key="c.id" class="cat-item"
               :class="{ active: activeCat === c.id }" @click="activeCat = c.id">
            {{ c.name }}
          </div>
        </div>
      </el-col>
      <!-- 菜品 -->
      <el-col :span="13">
        <div class="dish-list">
          <div v-for="d in filteredDishes" :key="d.id" class="dish-card soft-card">
            <div class="dish-img" :style="{ background: dishBg(d.id) }">{{ dishEmoji(d) }}</div>
            <div class="dish-info">
              <div class="name">{{ d.name }}</div>
              <div class="desc">{{ d.description }}</div>
              <div class="sales">月售 {{ d.sales }}</div>
              <div class="bottom">
                <span class="price">￥{{ d.price }}</span>
                <div class="stepper" v-if="cartMap[d.id]">
                  <el-button size="small" circle :disabled="merchant.status !== 1" @click="changeCart(d, -1)"><el-icon><Minus /></el-icon></el-button>
                  <b>{{ cartMap[d.id].quantity }}</b>
                  <el-button size="small" circle type="primary" :disabled="merchant.status !== 1" @click="changeCart(d, 1)"><el-icon><Plus /></el-icon></el-button>
                </div>
                <el-button v-else size="small" type="primary" circle :disabled="merchant.status !== 1" @click="changeCart(d, 1)">
                  <el-icon><Plus /></el-icon>
                </el-button>
              </div>
            </div>
          </div>
          <el-empty v-if="!filteredDishes.length" description="该分类暂无菜品" :image-size="80" />
        </div>
      </el-col>
      <!-- 购物车 -->
      <el-col :span="6">
        <div class="cart-panel soft-card">
          <h4>🛒 购物车</h4>
          <div class="cart-items">
            <div v-for="item in shopCartItems" :key="item.dishId" class="cart-item">
              <span class="n">{{ item.name }}</span>
              <span class="q">×{{ item.quantity }}</span>
              <span class="p">￥{{ (item.price * item.quantity).toFixed(2) }}</span>
            </div>
            <div v-if="!shopCartItems.length" class="cart-empty">还没挑选菜品哦~</div>
          </div>
          <div class="cart-footer">
            <div class="total">合计：<b class="price">￥{{ shopCartTotal.toFixed(2) }}</b></div>
            <el-button type="primary" style="width:100%" round :disabled="!shopCartItems.length || merchant.status !== 1"
                       @click="goSettle">
              {{ merchant.status === 1 ? '去结算' : '商家休息中' }}
            </el-button>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 顾客评价列表 -->
    <div v-show="activeTab === 'reviews'" class="review-panel soft-card">
      <div v-if="reviews.length">
        <div v-for="r in reviews" :key="r.id" class="review-item">
          <div class="review-head">
            <div class="flex" style="gap: 10px">
              <el-avatar :size="32" style="background: var(--brand-gradient)">{{ r.nickname?.[0] || '客' }}</el-avatar>
              <b>{{ r.nickname }}</b>
              <el-rate :model-value="r.rating" disabled size="small" />
            </div>
            <span class="review-time">{{ r.createTime }}</span>
          </div>
          <div class="review-content">{{ r.content || '用户未填写文字评价' }}</div>
        </div>
      </div>
      <el-empty v-else description="暂无顾客评价" />
    </div>

    <!-- 结算弹窗 -->
    <el-dialog v-model="settleVisible" title="确认订单" width="520px">
      <el-form label-width="90px">
        <el-form-item label="收货地址">
          <el-select v-model="form.addressId" placeholder="选择收货地址" style="width:100%">
            <el-option v-for="a in addresses" :key="a.id"
                       :label="`${a.consignee} ${a.phone} - ${a.detail}`" :value="a.id" />
          </el-select>
          <div style="margin-top:6px">
            <el-link type="primary" @click="$router.push('/address')">新增 / 管理地址</el-link>
          </div>
        </el-form-item>
        <el-form-item label="支付方式">
          <el-radio-group v-model="form.payMethod">
            <el-radio-button :value="1">余额（￥{{ balance }}）</el-radio-button>
            <el-radio-button :value="2">微信支付</el-radio-button>
            <el-radio-button :value="3">支付宝</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="口味偏好、放餐位置等（选填）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="price" style="margin-right:16px">￥{{ shopCartTotal.toFixed(2) }}</span>
        <el-button @click="settleVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitOrder">提交订单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../../api'
import { useAuthStore } from '../../store/auth'
import { dishEmoji as emojiOf, dishBg as bgOf } from '../../utils/dish'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const merchant = ref(null)
const categories = ref([])
const dishes = ref([])
const reviews = ref([])
const activeTab = ref('menu')
const activeCat = ref(0)
const cartMap = ref({})          // dishId -> {cartId, quantity, name, price}
const addresses = ref([])
const balance = ref(0)
const settleVisible = ref(false)
const submitting = ref(false)
const changing = ref(false)
const form = reactive({ addressId: null, payMethod: 2, remark: '' })

const logoColors = ['linear-gradient(135deg,#ff9a3d,#ff6d19)', 'linear-gradient(135deg,#42d392,#2f9e6e)',
  'linear-gradient(135deg,#6a8dff,#4c6ef5)', 'linear-gradient(135deg,#f77062,#fe5196)']
const logoBg = computed(() => logoColors[(+route.params.id) % 4])

const dishBg = id => bgOf(id)
const dishEmoji = d => emojiOf(d.id)

const filteredDishes = computed(() =>
  activeCat.value ? dishes.value.filter(d => d.categoryId === activeCat.value) : dishes.value)

const shopCartItems = computed(() =>
  Object.values(cartMap.value).filter(i => dishes.value.some(d => d.id === i.dishId)))

const shopCartTotal = computed(() =>
  shopCartItems.value.reduce((n, i) => n + i.price * i.quantity, 0))

async function load() {
  const id = route.params.id
  const [m, c, d, r] = await Promise.all([
    api.get(`/home/merchants/${id}`),
    api.get(`/home/merchants/${id}/categories`),
    api.get(`/home/merchants/${id}/dishes`),
    api.get(`/home/merchants/${id}/reviews`)
  ])
  merchant.value = m.data
  categories.value = c.data
  dishes.value = d.data
  reviews.value = r.data || []
  activeCat.value = c.data[0]?.id || 0
  if (auth.isLogin) {
    const cart = await api.get('/cart/list')
    cartMap.value = {}
    ;(cart.data || []).forEach(group => {
      if (String(group.merchantId) === String(id)) {
        group.items.forEach(i => {
          cartMap.value[i.dishId] = { cartId: i.cartId, dishId: i.dishId, quantity: i.quantity, name: i.name, price: i.price }
        })
      }
    })
  }
}

async function changeCart(dish, delta) {
  if (!auth.isLogin) {
    ElMessage.warning('请先登录')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (changing.value) return          // 防抖：后端是"累加"语义，连点会重复加购
  changing.value = true
  try {
    await doChangeCart(dish, delta)
  } finally {
    changing.value = false
  }
}

async function doChangeCart(dish, delta) {
  const cur = cartMap.value[dish.id]
  if (delta > 0) {
    const res = await api.post('/cart', { dishId: dish.id, quantity: 1 })
    if (res.code === 200) {
      if (cur) cur.quantity++
      else cartMap.value[dish.id] = { cartId: null, dishId: dish.id, quantity: 1, name: dish.name, price: +dish.price }
    }
  } else if (cur) {
    if (cur.quantity <= 1) {
      if (cur.cartId) await api.delete(`/cart/${cur.cartId}`)
      delete cartMap.value[dish.id]
    } else {
      if (cur.cartId) await api.put(`/cart/${cur.cartId}?quantity=${cur.quantity - 1}`)
      cur.quantity--
    }
  }
  if (!cartMap.value[dish.id]?.cartId) await syncCartIds()
  emitCartChanged()
}

// 通知外层布局刷新购物车角标
function emitCartChanged() {
  window.dispatchEvent(new CustomEvent('cart-changed'))
}

// 新加入的购物车项还没有 cartId，拉取一次真实列表对齐
async function syncCartIds() {
  const cart = await api.get('/cart/list')
  ;(cart.data || []).forEach(group => {
    if (String(group.merchantId) === String(route.params.id)) {
      group.items.forEach(i => {
        if (cartMap.value[i.dishId]) cartMap.value[i.dishId].cartId = i.cartId
      })
    }
  })
}

async function goSettle() {
  const res = await api.get('/address/list')
  addresses.value = res.data
  if (!addresses.value.length) {
    ElMessage.warning('请先添加收货地址')
    router.push('/address')
    return
  }
  form.addressId = (addresses.value.find(a => a.isDefault === 1) || addresses.value[0]).id
  const me = await api.get('/user/info')
  balance.value = me.data.balance
  settleVisible.value = true
}

async function submitOrder() {
  submitting.value = true
  try {
    await api.post('/order', {
      merchantId: merchant.value.id,
      addressId: form.addressId,
      remark: form.remark,
      payMethod: form.payMethod
    })
    ElMessage.success('下单成功！可到"我的订单"中完成支付')
    settleVisible.value = false
    window.dispatchEvent(new CustomEvent('cart-changed'))
    router.push('/orders')
  } finally {
    submitting.value = false
  }
}

// 从 /shop/1 切到 /shop/2 时组件会被复用，必须监听路由参数重新加载
watch(() => route.params.id, () => {
  if (route.params.id) {
    cartMap.value = {}
    activeCat.value = 0
    activeTab.value = 'menu'
    load()
  }
})

onMounted(load)
</script>

<style scoped>
.shop-header { display: flex; gap: 20px; padding: 24px; margin-bottom: 18px; }
.shop-logo {
  width: 96px; height: 96px; border-radius: 20px; flex-shrink: 0;
  color: #fff; font-size: 40px; font-weight: 700;
  display: flex; align-items: center; justify-content: center;
}
.info h2 { display: flex; align-items: center; gap: 10px; }
.desc { color: #909399; font-size: 13px; margin: 8px 0; }
.meta { display: flex; gap: 20px; font-size: 13px; color: #606266; }
.cat-list { padding: 8px; position: sticky; top: 84px; }
.cat-item { padding: 14px 16px; border-radius: 10px; cursor: pointer; color: #606266; transition: all .2s; }
.cat-item:hover { background: var(--brand-light); }
.cat-item.active { background: var(--brand-light); color: var(--brand); font-weight: 700; }
.dish-card { display: flex; gap: 14px; padding: 14px; margin-bottom: 14px; }
.dish-img {
  width: 86px; height: 86px; border-radius: 14px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center; font-size: 44px;
}
.dish-info { flex: 1; }
.dish-info .name { font-weight: 700; }
.dish-info .desc { color: #909399; font-size: 12px; margin: 4px 0; }
.dish-info .sales { color: #c0c4cc; font-size: 12px; }
.bottom { display: flex; justify-content: space-between; align-items: center; margin-top: 6px; }
.stepper { display: flex; align-items: center; gap: 8px; }
.cart-panel { position: sticky; top: 84px; padding: 18px; display: flex; flex-direction: column; max-height: 70vh; }
.cart-panel h4 { margin-bottom: 12px; }
.cart-items { flex: 1; overflow: auto; min-height: 120px; }
.cart-item { display: flex; gap: 8px; font-size: 13px; padding: 6px 0; border-bottom: 1px dashed #f0f0f0; }
.cart-item .n { flex: 1; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.cart-item .q { color: #909399; }
.cart-empty { color: #c0c4cc; text-align: center; padding: 30px 0; font-size: 13px; }
.cart-footer { padding-top: 12px; }
.total { text-align: right; margin-bottom: 10px; }
.shop-tabs { margin-bottom: 12px; }
.review-panel { padding: 20px 24px; }
.review-item { padding: 14px 0; border-bottom: 1px dashed #f0f0f0; }
.review-item:last-child { border-bottom: none; }
.review-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.review-time { color: #c0c4cc; font-size: 12px; }
.review-content { color: #606266; font-size: 14px; padding-left: 42px; line-height: 1.6; }
</style>
