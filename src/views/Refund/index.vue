<template>
  <div class="refund-container">
    <el-page-header @back="$router.back()" content="申请退票" />

    <el-card class="mt-4">
      <template #header><span>退票信息</span></template>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="订单编号">{{ order.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="车次">{{ order.trainNo }}</el-descriptions-item>
        <el-descriptions-item label="出发站">{{ order.fromStationName }}</el-descriptions-item>
        <el-descriptions-item label="到达站">{{ order.toStationName }}</el-descriptions-item>
        <el-descriptions-item label="乘车日期">{{ order.trainDate }}</el-descriptions-item>
        <el-descriptions-item label="发车时间">{{ order.startTime }}</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-card class="mt-4">
      <template #header><span>退票规则</span></template>
      <el-alert type="warning" :closable="false" show-icon>
        <template #title>退票手续费说明</template>
        <ul class="refund-rules">
          <li>开车前 <strong>15天以上</strong> 退票：免收手续费</li>
          <li>开车前 <strong>48小时～15天</strong>：收取票价 <strong>5%</strong> 手续费</li>
          <li>开车前 <strong>24～48小时</strong>：收取票价 <strong>10%</strong> 手续费</li>
          <li>开车前 <strong>不足24小时</strong>：收取票价 <strong>20%</strong> 手续费</li>
        </ul>
      </el-alert>
    </el-card>

    <el-card class="mt-4">
      <template #header><span>退票费用</span></template>
      <el-descriptions :column="1" border>
        <el-descriptions-item label="原票价">¥{{ order.totalAmount }}</el-descriptions-item>
        <el-descriptions-item label="手续费">¥{{ refundFee }}</el-descriptions-item>
        <el-descriptions-item label="退款金额">
          <span class="refund-amount">¥{{ refundAmount }}</span>
        </el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-card class="mt-4">
      <template #header><span>退票原因</span></template>
      <el-radio-group v-model="reason" style="display: flex; flex-direction: column; gap: 12px;">
        <el-radio value="行程变更">行程变更</el-radio>
        <el-radio value="买错车次/日期">买错车次/日期</el-radio>
        <el-radio value="重复购票">重复购票</el-radio>
        <el-radio value="其他原因">其他原因</el-radio>
      </el-radio-group>
      <el-input v-model="remark" type="textarea" :rows="3" placeholder="补充说明（选填）" style="margin-top: 12px;" />
    </el-card>

    <div class="actions mt-4">
      <el-button size="large" @click="$router.back()">取消</el-button>
      <el-popconfirm title="确认申请退票？退款将原路退回" @confirm="handleRefund">
        <template #reference>
          <el-button type="danger" size="large" :loading="isSubmitting">确认退票</el-button>
        </template>
      </el-popconfirm>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getOrderDetailApi, refundOrderApi } from '@/api/refund'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()
const orderId = route.params.orderId as string
const isSubmitting = ref(false)
const reason = ref('')
const remark = ref('')

const order = ref<any>({})

const refundFee = computed(() => {
  // 后端返回手续费，若未返回则默
  const fee = order.value.refundFee
  if (fee !== undefined) return fee.toFixed(2)
  return '0.00'
})
const refundAmount = computed(() => {
  const amount = order.value.refundAmount
  if (amount !== undefined) return amount.toFixed(2)
  return order.value.totalAmount || '0.00'
})

const handleRefund = async () => {
  if (!reason.value) return ElMessage.warning('请选择退票原因')
  isSubmitting.value = true
  try {
    await refundOrderApi(orderId)
    ElMessage.success('退票申请已提交，退款将在3个工作日内到账')
    router.push('/user/orders')
  } catch (e: any) {
    ElMessage.error('退票申请失败，请重试')
  } finally {
    isSubmitting.value = false
  }
}

onMounted(async () => {
  try {
    const res: any = await getOrderDetailApi(orderId)
    if (res) order.value = res
  } catch (e: any) {
    ElMessage.error('加载退票信息失败')
  }
})
</script>

<style scoped>
.refund-container { padding: 20px; max-width: 700px; margin: 0 auto; }
.mt-4 { margin-top: 20px; }
.refund-rules { margin: 8px 0 0; padding-left: 20px; line-height: 2; }
.refund-amount { font-size: 24px; font-weight: bold; color: #67c23a; }
.actions { text-align: center; padding: 20px 0; display: flex; gap: 16px; justify-content: center; }
</style>
