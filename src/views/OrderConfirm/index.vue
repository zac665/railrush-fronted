<template>
  <div class="confirm-container">
    <el-page-header @back="$router.back()" content="确认订单信息" />
    
    <el-card class="mt-4" v-if="ticketStore.selectedTrain">
      <h3>车次信息：{{ ticketStore.selectedTrain.trainNo }} ({{ ticketStore.selectedTrain.fromStationName }} - {{ ticketStore.selectedTrain.toStationName }})</h3>
      <p>出发时间：{{ ticketStore.selectedTrain.startTime }} | 座位类型：{{ formatSeatType(ticketStore.selectedSeatType) }}</p>
    </el-card>

    <el-card class="mt-4">
      <h3>选择乘车人</h3>
      <el-checkbox-group v-model="selectedPassengers">
        <el-checkbox v-for="p in passengers" :key="p.id" :label="p.id">{{ p.name }} ({{ p.idCard }})</el-checkbox>
      </el-checkbox-group>
    </el-card>

    <el-card class="mt-4" v-if="selectedPassengers.length > 0">
      <h3>选座 ({{ formatSeatType(ticketStore.selectedSeatType) }})</h3>
      <SeatSelector v-model="selectedSeats" :maxSelect="selectedPassengers.length" :soldSeats="['01A', '02F']" />
    </el-card>

    <div class="submit-area mt-4">
      <el-button type="primary" size="large" :loading="isSubmitting" @click="handleSubmit">
        提交订单 (共 {{ selectedPassengers.length }} 人)
      </el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useTicketStore } from '@/stores/ticket'
import { getConfirmInfoApi, submitOrderApi } from '@/api/order'
import SeatSelector from '@/components/SeatSelector.vue'
import { ElMessage } from 'element-plus'

const router = useRouter()
const ticketStore = useTicketStore()

const passengers = ref<any[]>([])
const selectedPassengers = ref<number[]>([])
const selectedSeats = ref<string[]>([])
const isSubmitting = ref(false)
let submitToken = ''

const formatSeatType = (type: string) => ({ SECOND_CLASS: '二等座', FIRST_CLASS: '一等座', BUSINESS_CLASS: '商务座' }[type] || type)

onMounted(async () => {
  if (!ticketStore.selectedTrain) return router.push('/search')
  try {
    const res: any = await getConfirmInfoApi({
      trainNo: ticketStore.selectedTrain.trainNo,
      trainDate: ticketStore.searchParams.trainDate,
      fromStation: ticketStore.searchParams.fromStation,
      toStation: ticketStore.searchParams.toStation,
      seatType: ticketStore.selectedSeatType
    })
    passengers.value = res.passengers || []
    submitToken = res.submitToken
  } catch (e: any) {
    ElMessage.error('加载乘车人信息失败')
  }
})

const handleSubmit = async () => {
  if (selectedPassengers.value.length === 0) return ElMessage.warning('请选择乘车人')
  
  isSubmitting.value = true
  try {
    const res: any = await submitOrderApi({
      trainNo: ticketStore.selectedTrain.trainNo,
      trainDate: ticketStore.searchParams.trainDate,
      seatType: ticketStore.selectedSeatType === 'SECOND_CLASS' ? 1 : 2,
      fromStation: ticketStore.searchParams.fromStation,
      toStation: ticketStore.searchParams.toStation,
      passengerIds: selectedPassengers.value
    }, submitToken)
    
    // 跳转到排队结果页
    router.push(`/order/result/${res.orderId}`)
  } catch (e) {
    isSubmitting.value = false
  }
}
</script>

<style scoped>
.confirm-container { padding: 20px; max-width: 800px; margin: 0 auto; }
.mt-4 { margin-top: 20px; }
.submit-area { text-align: center; margin-top: 30px; }
</style>
