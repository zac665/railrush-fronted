<template>
  <div class="home-container">
    <section class="hero-section">
      <div class="hero-content">
        <h1 class="hero-title">🚄 RailRush 火车票预订系统</h1>
        <p class="hero-subtitle">快速查询 · 实时余票 · 安全支付 · 轻松出行</p>
      </div>
      <el-card class="search-card" shadow="always">
        <el-form :model="ticketStore.searchParams" label-position="top" size="large">
          <div class="search-row">
            <el-form-item label="出发地" class="station-input">
              <el-select v-model="ticketStore.searchParams.fromStation" placeholder="请选择出发地" filterable clearable style="width: 100%">
                <template #prefix><el-icon><Location /></el-icon></template>
                <el-option v-for="s in stations" :key="s.name" :label="s.name" :value="s.name" />
              </el-select>
            </el-form-item>
            <div class="swap-btn" @click="swapStations">
              <el-icon :size="20"><Sort /></el-icon>
            </div>
            <el-form-item label="目的地" class="station-input">
              <el-select v-model="ticketStore.searchParams.toStation" placeholder="请选择目的地" filterable clearable style="width: 100%">
                <template #prefix><el-icon><LocationFilled /></el-icon></template>
                <el-option v-for="s in stations" :key="s.name" :label="s.name" :value="s.name" />
              </el-select>
            </el-form-item>
            <el-form-item label="出发日期" class="date-input">
              <el-date-picker v-model="ticketStore.searchParams.trainDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width: 100%" />
            </el-form-item>
          </div>
          <el-button type="primary" size="large" class="search-btn" @click="handleSearch">
            <el-icon><Search /></el-icon> 查询车次
          </el-button>
        </el-form>
      </el-card>
    </section>

    <!-- 数据统计 -->
    <section class="stats-section">
      <div class="stats-grid">
        <div class="stat-item">
          <div class="stat-number">5,000+</div>
          <div class="stat-label">日均车次</div>
        </div>
        <div class="stat-item">
          <div class="stat-number">2,500+</div>
          <div class="stat-label">覆盖站点</div>
        </div>
        <div class="stat-item">
          <div class="stat-number">100万+</div>
          <div class="stat-label">服务用户</div>
        </div>
        <div class="stat-item">
          <div class="stat-number">99.9%</div>
          <div class="stat-label">系统可用率</div>
        </div>
      </div>
    </section>

    <!-- 管理员入口 -->
    <section class="admin-section" v-if="userStore.isAdmin()">
      <div class="admin-banner">
        <div class="admin-info">
          <span class="admin-badge">管理员</span>
          <h3>后台管理功能</h3>
          <p>管理车次每日库存信息，支持增删改查操作</p>
        </div>
        <el-button type="warning" size="large" @click="$router.push('/admin/stock')">
          📦 进入库存管理
        </el-button>
      </div>
    </section>

    <!-- 查询历史 -->
    <section class="history-section" v-if="ticketStore.searchHistory.length">
      <div class="history-header">
        <h2 class="section-title">🕐 最近搜索</h2>
        <el-button text type="danger" @click="ticketStore.clearHistory()">清空历史</el-button>
      </div>
      <div class="history-list">
        <el-tag
          v-for="(h, i) in ticketStore.searchHistory"
          :key="i"
          size="large"
          effect="plain"
          class="history-tag"
          @click="useHistory(h)"
        >
          {{ h.from }} → {{ h.to }}（{{ h.date }}）
        </el-tag>
      </div>
    </section>

    <section class="features-section">
      <div class="feature-item">
        <div class="feature-icon">⚡</div>
        <h3>极速查询</h3>
        <p>毫秒级响应，覆盖全国铁路车次信息</p>
      </div>
      <div class="feature-item">
        <div class="feature-icon">🎯</div>
        <h3>实时余票</h3>
        <p>实时更新，余票数量一目了然</p>
      </div>
      <div class="feature-item">
        <div class="feature-icon">🔒</div>
        <h3>安全支付</h3>
        <p>多重加密保障，交易安全可靠</p>
      </div>
      <div class="feature-item">
        <div class="feature-icon">📱</div>
        <h3>订单管理</h3>
        <p>随时查看订单状态，出行无忧</p>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useTicketStore } from '@/stores/ticket'
import { getStationsApi } from '@/api/ticket'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/users'
import { Location, LocationFilled, Sort, Search } from '@element-plus/icons-vue'

const router = useRouter()
const ticketStore = useTicketStore()
const userStore = useUserStore()

const stations = ref<Array<{ name: string }>>([])

onMounted(async () => {
  try {
    const res: any = await getStationsApi()
    stations.value = res.list || res || []
  } catch (e: any) {
    // 站点加载失败不影响页面使用
  }
})

const swapStations = () => {
  const temp = ticketStore.searchParams.fromStation
  ticketStore.searchParams.fromStation = ticketStore.searchParams.toStation
  ticketStore.searchParams.toStation = temp
}

const handleSearch = () => {
  if (!ticketStore.searchParams.fromStation || !ticketStore.searchParams.toStation || !ticketStore.searchParams.trainDate) {
    return ElMessage.warning('请填写完整的查询条件')
  }
  ticketStore.addHistory()
  router.push('/search')
}

const useHistory = (item: { from: string; to: string; date: string }) => {
  ticketStore.useHistory(item)
  handleSearch()
}
</script>

<style scoped>
.home-container {
  min-height: 100%;
}

.hero-section {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  padding: 60px 20px 80px;
  text-align: center;
  position: relative;
}

.hero-title {
  color: #fff;
  font-size: 36px;
  font-weight: 700;
  margin-bottom: 12px;
}

.hero-subtitle {
  color: rgba(255, 255, 255, 0.85);
  font-size: 16px;
  margin-bottom: 40px;
  letter-spacing: 2px;
}


.search-card {
  max-width: 860px;
  margin: 0 auto;
  border-radius: 12px;
}

.search-row {
  display: flex;
  align-items: flex-end;
  gap: 12px;
}

.station-input {
  flex: 1;
}

.date-input {
  flex: 1;
}

.swap-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: #f0f2f5;
  cursor: pointer;
  margin-bottom: 22px;
  transition: all 0.3s;
  flex-shrink: 0;
}

.swap-btn:hover {
  background: #409eff;
  color: #fff;
}

.search-btn {
  width: 100%;
  height: 48px;
  font-size: 18px;
  border-radius: 8px;
  margin-top: 8px;
}

.features-section {
  display: flex;
  justify-content: center;
  gap: 32px;
  padding: 50px 20px;
  max-width: 960px;
  margin: 0 auto;
  flex-wrap: wrap;
}

.stats-section {
  max-width: 960px;
  margin: -40px auto 0;
  padding: 0 20px;
  position: relative;
  z-index: 1;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  background: #fff;
  border-radius: 12px;
  padding: 30px 20px;
  box-shadow: 0 4px 20px rgba(0,0,0,0.08);
}

.stat-item {
  text-align: center;
}

.stat-number {
  font-size: 28px;
  font-weight: 700;
  color: #409eff;
  margin-bottom: 6px;
}

.stat-label {
  font-size: 14px;
  color: #909399;
}

.admin-section {
  max-width: 960px;
  margin: 20px auto 0;
  padding: 0 20px;
}

.admin-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: linear-gradient(135deg, #ff9a56 0%, #ff6a00 100%);
  border-radius: 12px;
  padding: 24px 32px;
  color: #fff;
}

.admin-info h3 {
  margin: 4px 0;
  font-size: 20px;
}

.admin-info p {
  margin: 0;
  opacity: 0.9;
  font-size: 14px;
}

.admin-badge {
  display: inline-block;
  background: rgba(255,255,255,0.25);
  padding: 2px 10px;
  border-radius: 12px;
  font-size: 12px;
}

.history-section {
  max-width: 960px;
  margin: 0 auto;
  padding: 30px 20px 0;
}

.history-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.history-header .section-title {
  margin-bottom: 0;
}

.history-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.history-tag {
  cursor: pointer;
  transition: all 0.2s;
}

.history-tag:hover {
  color: #409eff;
  border-color: #409eff;
}

.feature-item {
  text-align: center;
  flex: 1;
  min-width: 180px;
}

.feature-icon {
  font-size: 40px;
  margin-bottom: 12px;
}

.feature-item h3 {
  font-size: 18px;
  margin-bottom: 8px;
  color: #303133;
}

.feature-item p {
  font-size: 14px;
  color: #909399;
}

.section-title {
  font-size: 24px;
  text-align: center;
  margin-bottom: 30px;
  color: #303133;
}

@media (max-width: 768px) {
  .search-row {
    flex-direction: column;
  }
  .swap-btn {
    margin: 0 auto;
    transform: rotate(90deg);
  }
  .stats-grid {
    grid-template-columns: repeat(2, 1fr);
  }
  .hero-title {
    font-size: 26px;
  }
}
</style>