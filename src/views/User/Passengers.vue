<template>
  <div class="passengers-container">
    <el-page-header @back="$router.back()" content="常用乘车人" />

    <el-card class="mt-4">
      <template #header>
        <div class="card-header">
          <span>乘车人列表</span>
          <el-button type="primary" @click="showAddDialog = true">+ 添加乘车人</el-button>
        </div>
      </template>

      <el-table :data="passengers" style="width: 100%">
        <el-table-column prop="name" label="姓名" width="120" />
        <el-table-column prop="idCard" label="身份证号" width="200">
          <template #default="{ row }">{{ maskIdCard(row.idCard) }}</template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="150" />
        <el-table-column label="操作">
          <template #default="{ row }">
            <el-popconfirm title="确定删除该乘车人？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button type="danger" text>删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!passengers.length" description="暂无常用乘车人，点击上方按钮添加" />
    </el-card>

    <!-- 添加乘车人对话框 -->
    <el-dialog v-model="showAddDialog" title="添加乘车人" width="480px">
      <el-form :model="newPassenger" label-width="90px">
        <el-form-item label="姓名">
          <el-input v-model="newPassenger.name" placeholder="请输入真实姓名" />
        </el-form-item>
        <el-form-item label="身份证号">
          <el-input v-model="newPassenger.idCard" placeholder="请输入18位身份证号" maxlength="18" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="newPassenger.phone" placeholder="请输入手机号" maxlength="11" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showAddDialog = false">取消</el-button>
        <el-button type="primary" @click="handleAdd">确认添加</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { getPassengersApi, addPassengerApi, deletePassengerApi } from '@/api/passenger'
import { ElMessage } from 'element-plus'

const passengers = ref<Array<{ id: number; name: string; idCard: string; phone: string }>>([])
const showAddDialog = ref(false)
const newPassenger = reactive({ name: '', idCard: '', phone: '' })

const maskIdCard = (id: string) => id.length > 8 ? id.slice(0, 4) + '**********' + id.slice(-4) : id

const handleAdd = async () => {
  if (!newPassenger.name || !newPassenger.idCard) return ElMessage.warning('请填写姓名和身份证号')
  if (newPassenger.idCard.length !== 18) return ElMessage.error('身份证号必须为18位')
  try {
    const res: any = await addPassengerApi(newPassenger)
    passengers.value.push(res || { id: Date.now(), ...newPassenger })
    showAddDialog.value = false
    newPassenger.name = ''
    newPassenger.idCard = ''
    newPassenger.phone = ''
    ElMessage.success('添加成功')
  } catch (e: any) {
    ElMessage.error('添加失败，请重试')
  }
}

const handleDelete = async (id: number) => {
  try {
    await deletePassengerApi(id)
    passengers.value = passengers.value.filter(p => p.id !== id)
    ElMessage.success('删除成功')
  } catch (e: any) {
    ElMessage.error('删除失败，请重试')
  }
}

onMounted(async () => {
  try {
    const res: any = await getPassengersApi()
    passengers.value = res.list || res || []
  } catch (e: any) {
    ElMessage.error('加载乘车人列表失败')
  }
})
</script>

<style scoped>
.passengers-container { padding: 20px; max-width: 800px; margin: 0 auto; }
.mt-4 { margin-top: 20px; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
</style>
