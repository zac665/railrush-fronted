<template>
  <div class="search-list-container">
    <el-button @click="$router.push('/')" text>← 返回修改条件</el-button>
    <el-skeleton :loading="isLoading" animated :count="5" class="mt-4">
      <template #template><el-skeleton-item variant="rect" style="height: 80px; margin-bottom: 10px;" /></template>
      <template #default>
        <el-card v-for="train in trainList" :key="train.trainNo" class="train-card" shadow="hover">
          <div class="train-info">
            <div class="time-info">
              <span class="time">{{ train.startTime }}</span>
              <span class="duration">{{ train.duration }}</span>
              <span class="time">{{ train.arriveTime }}</span>
            </div>
            <div class="station-info">
              <span>{{ train.fromStationName }}</span> -> <span>{{ train.toStationName }}</span>
            </div>
            <div class="seat-info">
              <template v-for="(seat, type) in train.seats" :key="type">
                <el-button v-if="seat" :type="seat.stock > 0 ? 'primary' : 'info'" :disabled="seat.stock === 0" @click="goToConfirm(train, type)">
                  {{ formatSeatType(type) }}: ¥{{ seat.price }} ({{ seat.stock > 0 ? `余${seat.stock}张` : '售罄' }})
                </el-button>
              </template>
            </div>
          </div>
        </el-card>
        <el-empty v-if="!trainList.length && !isLoading" description="暂无符合条件的车次" />
      </template>
    </el-skeleton>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useTicketStore } from '@/stores/ticket'
import { getTrainListApi } from '@/api/ticket'

const router = useRouter()
const ticketStore = useTicketStore()
const trainList = ref<any[]>([])
const isLoading = ref(false)

const formatSeatType = (type: string) => ({ SECOND_CLASS: '二等座', FIRST_CLASS: '一等座', BUSINESS_CLASS: '商务座' }[type] || type)

const fetchData = async () => {
  isLoading.value = true
  try {
    const res: any = await getTrainListApi(ticketStore.searchParams)
    trainList.value = res.trains || []
  } finally { isLoading.value = false }
}

const goToConfirm = (train: any, seatType: string) => {
  ticketStore.selectedTrain = train
  ticketStore.selectedSeatType = seatType
  router.push('/order/confirm')
}

onMounted(fetchData)
</script>

<style scoped>
.search-list-container { padding: 20px; }
.train-card { margin-bottom: 15px; }
.train-info { display: flex; justify-content: space-between; align-items: center; }
.time-info, .station-info { display: flex; flex-direction: column; align-items: center; width: 150px; }
.time { font-size: 24px; font-weight: bold; }
.duration { font-size: 12px; color: #999; }
.seat-info { display: flex; gap: 10px; flex: 1; justify-content: flex-end; }
.mt-4 { margin-top: 16px; }
</style>
