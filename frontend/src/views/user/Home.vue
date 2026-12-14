<template>
  <div class="page-container">
    <!-- Banner -->
    <div class="banner soft-card">
      <div class="banner-text">
        <h2>今天想吃点什么？</h2>
        <p>周边美食 30 分钟送达</p>
        <div class="search-box">
          <el-input v-model="keyword" size="large" placeholder="搜索店铺 / 分类，如：奶茶、面、烧烤" clearable @keyup.enter="load">
            <template #append>
              <el-button type="primary" @click="load">搜一搜</el-button>
            </template>
          </el-input>
        </div>
        <div class="hot-tags">
          <el-tag v-for="t in hotTags" :key="t" class="hot-tag" effect="plain" round @click="keyword = t; load()">{{ t }}</el-tag>
        </div>
      </div>
      <div class="banner-emoji">🍜🍔🍟🧋</div>
    </div>

    <!-- 店铺列表 -->
    <div class="section-title">
      <h3>{{ keyword ? `“${keyword}” 的搜索结果` : '附近商家' }}</h3>
      <span class="count" v-if="merchants.length">共 {{ merchants.length }} 家</span>
    </div>
    <el-row :gutter="18" v-loading="loading">
      <el-col :span="12" v-for="m in merchants" :key="m.id">
        <div class="shop-card soft-card" @click="$router.push('/shop/' + m.id)">
          <div class="shop-logo" :style="{ background: logoBg(m.id) }">{{ m.shopName?.[0] }}</div>
          <div class="shop-info">
            <div class="shop-name">
              {{ m.shopName }}
              <el-tag size="small" effect="plain" round>{{ m.category }}</el-tag>
            </div>
            <div class="shop-desc">{{ m.shopDesc }}</div>
            <div class="shop-meta">
              <span class="rating">⭐ {{ m.rating }}</span>
              <span class="addr">📍 {{ m.address }}</span>
              <span class="status-tag" :class="{ open: m.status === 1 }">
                {{ m.status === 1 ? '营业中' : '休息中' }}
              </span>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>
    <el-empty v-if="!loading && !merchants.length" description="没有找到相关商家，换个关键词试试吧~" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'

const keyword = ref('')
const merchants = ref([])
const loading = ref(false)
const hotTags = ['奶茶甜点', '快餐便当', '面食粥品', '烧烤炸串']

const logoColors = [
  'linear-gradient(135deg,#ff9a3d,#ff6d19)',
  'linear-gradient(135deg,#42d392,#2f9e6e)',
  'linear-gradient(135deg,#6a8dff,#4c6ef5)',
  'linear-gradient(135deg,#f77062,#fe5196)'
]
function logoBg(id) {
  return logoColors[id % logoColors.length]
}

async function load() {
  loading.value = true
  try {
    const res = await api.get('/home/merchants', { params: { keyword: keyword.value || undefined } })
    merchants.value = res.data
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.banner {
  display: flex;
  align-items: center;
  padding: 36px 40px;
  background: linear-gradient(120deg, #fff 30%, #fff3ea 100%);
  margin-bottom: 24px;
}
.banner-text { flex: 1; }
.banner-text h2 { font-size: 30px; margin-bottom: 6px; }
.banner-text p { color: #909399; margin-bottom: 20px; }
.search-box { max-width: 520px; }
.hot-tags { margin-top: 14px; display: flex; gap: 8px; }
.hot-tag { cursor: pointer; }
.banner-emoji { font-size: 64px; letter-spacing: 8px; user-select: none; }
.section-title {
  display: flex; align-items: baseline; gap: 10px;
  margin-bottom: 14px;
}
.section-title h3 { font-size: 19px; }
.section-title .count { color: #909399; font-size: 13px; }
.shop-card {
  display: flex; gap: 16px;
  padding: 18px;
  margin-bottom: 18px;
  cursor: pointer;
  transition: all .25s;
}
.shop-card:hover { transform: translateY(-3px); box-shadow: 0 10px 26px rgba(0,0,0,.09); }
.shop-logo {
  width: 84px; height: 84px;
  border-radius: 16px;
  color: #fff; font-size: 34px; font-weight: 700;
  display: flex; align-items: center; justify-content: center;
  flex-shrink: 0;
}
.shop-info { flex: 1; overflow: hidden; }
.shop-name { font-size: 17px; font-weight: 700; display: flex; align-items: center; gap: 8px; }
.shop-desc { color: #909399; font-size: 13px; margin: 6px 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.shop-meta { display: flex; gap: 16px; color: #606266; font-size: 13px; align-items: center; }
.rating { color: #ff9900; font-weight: 600; }
.status-tag { font-size: 12px; color: #909399; }
.status-tag.open { color: #2f9e6e; }
</style>
