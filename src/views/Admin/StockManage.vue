<template>
  <div class="stock-container">
    <el-page-header @back="$router.push('/')" content="车次每日库存管理" />

    <!-- 搜索筛选 -->
    <el-card class="mt-4">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="车次号">
          <el-input v-model="searchForm.trainNo" placeholder="如 G101" clearable style="width: 140px" />
        </el-form-item>
        <el-form-item label="日期">
          <el-date-picker v-model="searchForm.trainDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width: 160px" />
        </el-form-item>
        <el-form-item label="座位类型">
          <el-select v-model="searchForm.seatType" placeholder="全部" clearable style="width: 140px">
            <el-option label="二等座" value="SECOND_CLASS" />
            <el-option label="一等座" value="FIRST_CLASS" />
            <el-option label="商务座" value="BUSINESS_CLASS" />
            <el-option label="卧铺" value="SLEEPER_BERTH" />
            <el-option label="硬座" value="HARD_SEAT" />
            <el-option label="软座" value="HARD_BED" />
            <el-option label="无座" value="STANDING" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="fetchData">查询</el-button>
          <el-button type="success" @click="openDialog()">+ 新增库存</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 数据表格 -->
    <el-card class="mt-4">
      <el-table :data="stockList" v-loading="loading" style="width: 100%" empty-text="暂无库存数据">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="trainNo" label="车次号" width="100" />
        <el-table-column prop="trainDate" label="日期" width="120" />
        <el-table-column prop="seatType" label="座位类型" width="120">
          <template #default="{ row }">
            <el-tag :type="seatTagType(row.seatType)">{{ formatSeatType(row.seatType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="price" label="票价(元)" width="100">
          <template #default="{ row }">¥{{ row.price }}</template>
        </el-table-column>
        <el-table-column prop="total" label="总票数" width="90" />
        <el-table-column prop="sold" label="已售" width="80" />
        <el-table-column label="剩余" width="90">
          <template #default="{ row }">
            <span :class="{ 'low-stock': row.stock < 20 }">{{ row.stock }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" min-width="160">
          <template #default="{ row }">
            <el-button type="primary" text size="small" @click="openDialog(row)">编辑</el-button>
            <el-popconfirm title="确认删除该库存记录？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button type="danger" text size="small">删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增/编辑对话框 -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑库存' : '新增库存'" width="520px">
      <el-form :model="form" label-width="100px" :rules="rules" ref="formRef">
        <el-form-item label="车次号" prop="trainNo">
          <el-input v-model="form.trainNo" placeholder="如 G101" />
        </el-form-item>
        <el-form-item label="发车日期" prop="trainDate">
          <el-date-picker v-model="form.trainDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width: 100%" />
        </el-form-item>
        <el-form-item label="座位类型" prop="seatType">
          <el-select v-model="form.seatType" placeholder="请选择" style="width: 100%">
            <el-option label="二等座" value="SECOND_CLASS" />
            <el-option label="一等座" value="FIRST_CLASS" />
            <el-option label="商务座" value="BUSINESS_CLASS" />
          </el-select>
        </el-form-item>
        <el-form-item label="票价(元)" prop="price">
          <el-input-number v-model="form.price" :min="0" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="总票数" prop="total">
          <el-input-number v-model="form.total" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="已售票数">
          <el-input :model-value="form.sold" disabled />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">确认</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { getStockListApi, addStockApi, updateStockApi, deleteStockApi } from '@/api/ticket'
import { ElMessage } from 'element-plus'
import type { FormInstance } from 'element-plus'

const loading = ref(false)
const submitting = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const editId = ref(0)
const formRef = ref<FormInstance>()

const stockList = ref<any[]>([])

const searchForm = reactive({
  trainNo: '',
  trainDate: '',
  seatType: ''
})

const form = reactive({
  trainNo: '',
  trainDate: '',
  seatType: '',
  price: 0,
  total: 200,
  sold: 0
})

const rules = {
  trainNo: [{ required: true, message: '请输入车次号', trigger: 'blur' }],
  trainDate: [{ required: true, message: '请选择日期', trigger: 'change' }],
  seatType: [{ required: true, message: '请选择座位类型', trigger: 'change' }],
  price: [{ required: true, message: '请输入票价', trigger: 'blur' }],
  total: [{ required: true, message: '请输入总票数', trigger: 'blur' }]
}

const formatSeatType = (type: string) =>
  ({ SECOND_CLASS: '二等座', FIRST_CLASS: '一等座', BUSINESS_CLASS: '商务座' }[type] || type)

const seatTagType = (type: string) =>
  ({ SECOND_CLASS: 'primary', FIRST_CLASS: 'success', BUSINESS_CLASS: 'warning' }[type] || 'info') as any

const fetchData = async () => {
  loading.value = true
  try {
    const res: any = await getStockListApi(searchForm)
    stockList.value = res.list || res || []
  } catch (e: any) {
    ElMessage.error('加载库存数据失败')
  } finally {
    loading.value = false
  }
}

const openDialog = (row?: any) => {
  if (row) {
    isEdit.value = true
    editId.value = row.id
    form.trainNo = row.trainNo
    form.trainDate = row.trainDate
    form.seatType = row.seatType
    form.price = row.price
    form.total = row.total
    form.sold = row.sold
  } else {
    isEdit.value = false
    editId.value = 0
    form.trainNo = ''
    form.trainDate = ''
    form.seatType = ''
    form.price = 0
    form.total = 200
    form.sold = 0
  }
  dialogVisible.value = true
}

const handleSubmit = async () => {
  if (!formRef.value) return
  await formRef.value.validate()
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateStockApi(editId.value, form)
      ElMessage.success('修改成功')
    } else {
      await addStockApi(form)
      ElMessage.success('添加成功')
    }
    dialogVisible.value = false
    fetchData()
  } catch (e: any) {
    ElMessage.error(isEdit.value ? '修改失败' : '添加失败')
  } finally {
    submitting.value = false
  }
}

const handleDelete = async (id: number) => {
  try {
    await deleteStockApi(id)
    ElMessage.success('删除成功')
    fetchData()
  } catch (e: any) {
    ElMessage.error('删除失败')
  }
}

onMounted(fetchData)
</script>

<style scoped>
.stock-container { padding: 20px; max-width: 1100px; margin: 0 auto; }
.mt-4 { margin-top: 16px; }
.low-stock { color: #f56c6c; font-weight: bold; }
</style>
