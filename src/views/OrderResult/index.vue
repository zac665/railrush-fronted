<template>
  <!-- 排队与支付页 -->
  <div class="result-container">
    <el-card>
      <h2>订单处理中...</h2>
      <el-progress :percentage="percent" :status="status" :stroke-width="20" />
      <p class="msg">{{ message }}</p>
      
      <div v-if="status === 'success'" class="pay-area">
        <p>抢票成功！请在 15 分钟内完成支付。</p>
        <el-button type="primary" size="large" @click="handlePay">模拟支付 (¥{{ amount }})</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { queryStatusApi, payOrderApi } from '@/api/order'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()
const orderId = route.params.orderId as string

const percent = ref(0)
const status = ref<'' | 'success' | 'exception'>('')
const message = ref('正在排队，请耐心等待...')
const amount = ref(0)
let timer: any = null

const startPolling = () => {
  let count = 0
  timer = setInterval(async () => {
    count++
    try {
      const res: any = await queryStatusApi(orderId)
      if (res.status === 'SUCCESS') {
        clearInterval(timer)
        percent.value = 100
        status.value = 'success'
        message.value = '抢票成功！'
        amount.value = res.amount || 0
      } else if (res.status === 'FAILED') {
        clearInterval(timer)
        status.value = 'exception'
        message.value = '很遗憾，票已售罄。'
      } else {
        percent.value = Math.min(90, count * 10)
        message.value = `前方还有 ${res.waitCount || 0} 人排队...`
      }
    } catch (e) {
      clearInterval(timer)
      status.value = 'exception'
      message.value = '系统异常，请重试'
    }
  }, 2000)
}

const handlePay = async () => {
  try {
    await payOrderApi(orderId)
    ElMessage.success('支付成功，正在出票...')
    router.push('/user/orders')
  } catch (e: any) {
    ElMessage.error('支付失败，请重试')
  }
}

onMounted(startPolling)
onUnmounted(() => { if (timer) clearInterval(timer) })
</script>

<style scoped>
.result-container { padding: 50px 20px; max-width: 600px; margin: 0 auto; }
.msg { text-align: center; margin: 20px 0; font-size: 16px; color: #666; }
.pay-area { text-align: center; margin-top: 30px; }
</style>
