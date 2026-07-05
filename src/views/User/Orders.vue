<template>
  <div class="orders-container">
    <h2>我的订单</h2>
    <el-table :data="orders" style="width: 100%" empty-text="暂无订单">
      <el-table-column prop="orderNo" label="订单号" width="200" />
      <el-table-column prop="trainNo" label="车次" width="100" />
      <el-table-column prop="routeText" label="行程" width="180" />
      <el-table-column prop="trainDate" label="乘车日期" width="120" />
      <el-table-column prop="totalAmount" label="总金额" width="100">
        <template #default="{ row }">¥{{ row.totalAmount }}</template>
      </el-table-column>
      <el-table-column prop="statusText" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)">{{ row.statusText }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="180" />
      <el-table-column label="操作" min-width="200">
        <template #default="{ row }">
          <el-button type="primary" text @click="$router.push(`/order/detail/${row.id}`)">查看详情</el-button>
          <el-button v-if="row.status === 3" type="warning" text @click="$router.push(`/refund/${row.id}`)">退票</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getMyOrdersApi } from '@/api/order'
import { ElMessage } from 'element-plus'

const orders = ref<any[]>([])

const statusTagType = (status: number) => {
  if (status === 3) return 'success'
  if (status === 4) return 'danger'
  if (status === 5) return 'info'
  return 'warning'
}

onMounted(async () => {
  try {
    const res: any = await getMyOrdersApi()
    orders.value = res.list || res || []
  } catch (e: any) {
    ElMessage.error('加载订单列表失败')
  }
})
</script>

<style scoped>
.orders-container { padding: 20px; }
</style>
