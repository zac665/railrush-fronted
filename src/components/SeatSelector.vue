<template>
  <!-- 选座组件 -->
  <div class="seat-selector">
    <div class="seat-row" v-for="col in 5" :key="col">
      <div v-for="row in ['A', 'B', 'C', 'aisle', 'D', 'F']" :key="`${col}${row}`"
        class="seat"
        :class="{ 
          'aisle-space': row === 'aisle',
          'selected': row !== 'aisle' && isSelected(`${col < 10 ? '0' + col : col}${row}`),
          'disabled': row !== 'aisle' && isSold(`${col < 10 ? '0' + col : col}${row}`) 
        }"
        @click="row !== 'aisle' && toggleSeat(`${col < 10 ? '0' + col : col}${row}`)">
        {{ row !== 'aisle' ? `${col < 10 ? '0' + col : col}${row}` : '' }}
      </div>
    </div>
    <p class="tip">提示：系统优先分配连座，如需指定请点击上方座位（最多选 {{ maxSelect }} 个）。</p>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
const props = defineProps<{ maxSelect: number, soldSeats: string[], modelValue?: string[] }>()
const emit = defineEmits(['update:modelValue'])
const selectedSeats = ref<string[]>(props.modelValue || [])

watch(() => props.modelValue, (newVal) => { if (newVal) selectedSeats.value = newVal })
const isSelected = (seat: string) => selectedSeats.value.includes(seat)
const isSold = (seat: string) => props.soldSeats.includes(seat)

const toggleSeat = (seat: string) => {
  if (isSold(seat)) return
  if (isSelected(seat)) selectedSeats.value = selectedSeats.value.filter(s => s !== seat)
  else {
    if (selectedSeats.value.length >= props.maxSelect) selectedSeats.value.shift()
    selectedSeats.value.push(seat)
  }
  emit('update:modelValue', selectedSeats.value)
}
</script>

<style scoped>
.seat-selector { padding: 20px; background: #f9f9f9; border-radius: 8px; }
.seat-row { display: flex; gap: 10px; justify-content: center; margin-bottom: 10px; }
.seat { width: 45px; height: 45px; border: 1px solid #dcdfe6; border-radius: 4px; display: flex; align-items: center; justify-content: center; cursor: pointer; background: #fff; }
.seat.selected { background-color: #409eff; color: white; border-color: #409eff; }
.seat.disabled { background-color: #f5f7fa; color: #c0c4cc; cursor: not-allowed; text-decoration: line-through; }
.seat.aisle-space { width: 30px; border: none; background: transparent; cursor: default; }
.tip { font-size: 12px; color: #909399; text-align: center; margin-top: 10px; }
</style>
