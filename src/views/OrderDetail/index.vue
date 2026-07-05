<template>
  <div class="detail-container">
    <el-page-header @back="$router.back()" content="订单详情" />

    <el-skeleton :loading="loading" animated :count="3" class="mt-4">
      <template #template><el-skeleton-item variant="rect" style="height: 60px; margin-bottom: 12px;" /></template>
      <template #default>
        <!-- 订单状态 -->
        <el-card class="mt-4 status-card" :class="statusClass">
          <div class="status-header">
            <el-icon :size="32"><component :is="statusIcon" /></el-icon>
            <div>
              <h2>{{ order.statusText }}</h2>
              <p class="status-desc">{{ statusDesc }}</p>
            </div>
          </div>
        </el-card>

        <!-- 行程信息 -->
        <el-card class="mt-4">
          <template #header><span>🚄 行程信息</span></template>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="车次">{{ order.trainNo }}</el-descriptions-item>
            <el-descriptions-item label="乘车日期">{{ order.trainDate }}</el-descriptions-item>
            <el-descriptions-item label="出发站">{{ order.fromStationName }}</el-descriptions-item>
            <el-descriptions-item label="到达站">{{ order.toStationName }}</el-descriptions-item>
            <el-descriptions-item label="发车时间">{{ order.startTime }}</el-descriptions-item>
            <el-descriptions-item label="到达时间">{{ order.arriveTime }}</el-descriptions-item>
            <el-descriptions-item label="座位类型">{{ formatSeatType(order.seatType) }}</el-descriptions-item>
            <el-descriptions-item label="座位号">{{ order.seatNo || '系统分配' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>

        <!-- 乘车人信息 -->
        <el-card class="mt-4">
          <template #header><span>👤 乘车人</span></template>
          <el-table :data="order.passengers || []" style="width: 100%">
            <el-table-column prop="name" label="姓名" width="120" />
            <el-table-column prop="idCard" label="证件号" width="200">
              <template #default="{ row }">{{ maskId(row.idCard) }}</template>
            </el-table-column>
            <el-table-column prop="seatNo" label="座位" />
            <el-table-column prop="ticketPrice" label="票价">
              <template #default="{ row }">¥{{ row.ticketPrice }}</template>
            </el-table-column>
          </el-table>
        </el-card>

        <!-- 费用明细 -->
        <el-card class="mt-4">
          <template #header><span>💰 费用明细</span></template>
          <el-descriptions :column="1" border>
            <el-descriptions-item label="订单编号">{{ order.orderNo }}</el-descriptions-item>
            <el-descriptions-item label="票价合计">¥{{ order.totalAmount }}</el-descriptions-item>
            <el-descriptions-item label="手续费">¥0.00</el-descriptions-item>
            <el-descriptions-item label="实付金额">
              <span class="total-price">¥{{ order.totalAmount }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="下单时间">{{ order.createTime }}</el-descriptions-item>
            <el-descriptions-item label="支付时间">{{ order.payTime || '未支付' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>

        <!-- 操作按钮 -->
        <div class="actions mt-4" v-if="order.status === 3">
          <el-button type="danger" size="large" @click="$router.push(`/refund/${orderId}`)">申请退票</el-button>
        </div>
      </template>
    </el-skeleton>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { getOrderDetailApi } from '@/api/refund'
import { CircleCheckFilled, CircleCloseFilled, Clock } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const route = useRoute()
const orderId = route.params.orderId as string
const loading = ref(false)

const order = ref<any>({})

const formatSeatType = (t: string) => ({ SECOND_CLASS: '二等座', FIRST_CLASS: '一等座', BUSINESS_CLASS: '商务座' }[t] || t || '-')
const maskId = (id: string) => id?.length > 8 ? id.slice(0, 4) + '**********' + id.slice(-4) : id || '-'

const statusClass = computed(() => {
  if (order.value.status === 3) return 'status-paid'
  if (order.value.status === 4) return 'status-refund'
  return 'status-pending'
})

const statusIcon = computed(() => {
  if (order.value.status === 3) return CircleCheckFilled
  if (order.value.status === 4) return CircleCloseFilled
  return Clock
})

const statusDesc = computed(() => {
  if (order.value.status === 3) return '请在发车前到站乘车'
  if (order.value.status === 4) return '退票金额将在3个工作日内原路退回'
  return '请在规定时间内完成支付'
})

onMounted(async () => {
  loading.value = true
  try {
    const res: any = await getOrderDetailApi(orderId)
    if (res) order.value = res
  } catch (e: any) {
    ElMessage.error('加载订单详情失败')
  } finally { loading.value = false }
})
</script>

<style scoped>
.detail-container { padding: 20px; max-width: 800px; margin: 0 auto; }
.mt-4 { margin-top: 20px; }
.status-card { border-left: 4px solid #e6a23c; }
.status-paid { border-left-color: #67c23a; }
.status-refund { border-left-color: #f56c6c; }
.status-pending { border-left-color: #e6a23c; }
.status-header { display: flex; align-items: center; gap: 16px; }
.status-header h2 { margin: 0; font-size: 22px; }
.status-desc { margin: 4px 0 0; color: #909399; font-size: 14px; }
.total-price { font-size: 20px; font-weight: bold; color: #f56c6c; }
.actions { text-align: center; padding: 20px 0; }
</style>
