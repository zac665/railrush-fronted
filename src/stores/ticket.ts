import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useTicketStore = defineStore('ticket', () => {
  const searchParams = ref({ fromStation: '', toStation: '', trainDate: '' })
  const selectedTrain = ref<any>(null)
  const selectedSeatType = ref('')

  // 搜索历史（内存存储，不持久化）
  const searchHistory = ref<Array<{ from: string; to: string; date: string; time: number }>>([])

  const addHistory = () => {
    const { fromStation, toStation, trainDate } = searchParams.value
    if (!fromStation || !toStation || !trainDate) return
    const entry = { from: fromStation, to: toStation, date: trainDate, time: Date.now() }
    searchHistory.value = [
      entry,
      ...searchHistory.value.filter(h => !(h.from === entry.from && h.to === entry.to))
    ].slice(0, 10)
  }

  const clearHistory = () => {
    searchHistory.value = []
  }

  const useHistory = (item: { from: string; to: string; date: string }) => {
    searchParams.value.fromStation = item.from
    searchParams.value.toStation = item.to
    searchParams.value.trainDate = item.date
  }

  return { searchParams, selectedTrain, selectedSeatType, searchHistory, addHistory, clearHistory, useHistory }
})
