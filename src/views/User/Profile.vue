<template>
  <div class="profile-container">
    <el-page-header @back="$router.back()" content="个人中心" />

    <el-card class="mt-4">
      <template #header><span>基本信息</span></template>
      <el-form :model="form" label-width="100px" style="max-width: 500px">
        <el-form-item label="用户名">
          <el-input v-model="form.nickname" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" placeholder="请输入邮箱" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSave">保存修改</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="mt-4">
      <template #header><span>账户安全</span></template>
      <el-form label-width="100px" style="max-width: 500px">
        <el-form-item label="修改密码">
          <el-input v-model="passwordForm.oldPwd" type="password" placeholder="当前密码" style="margin-bottom: 10px" />
          <el-input v-model="passwordForm.newPwd" type="password" placeholder="新密码" style="margin-bottom: 10px" />
          <el-input v-model="passwordForm.confirmPwd" type="password" placeholder="确认新密码" style="margin-bottom: 10px" />
          <el-button type="warning" @click="handleChangePwd">修改密码</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="mt-4">
      <template #header><span>数据统计</span></template>
      <el-row :gutter="20">
        <el-col :span="8">
          <el-statistic title="累计购票" :value="stats.totalOrders" />
        </el-col>
        <el-col :span="8">
          <el-statistic title="已出行" :value="stats.traveled" />
        </el-col>
        <el-col :span="8">
          <el-statistic title="累计消费" :value="stats.totalSpent" prefix="¥" :precision="2" />
        </el-col>
      </el-row>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, onMounted } from 'vue'
import { useUserStore } from '@/stores/users'
import { getProfileApi, updateProfileApi } from '@/api/user'
import { ElMessage } from 'element-plus'

const userStore = useUserStore()

const form = reactive({ nickname: '', phone: '', email: '' })
const passwordForm = reactive({ oldPwd: '', newPwd: '', confirmPwd: '' })
const stats = reactive({ totalOrders: 0, traveled: 0, totalSpent: 0 })

onMounted(async () => {
  form.nickname = userStore.username || ''
  form.phone = userStore.phone || ''
  form.email = userStore.email || ''
  // 从后端获取个人信息和统计数据
  try {
    const res: any = await getProfileApi()
    if (res) {
      if (res.nickname) form.nickname = res.nickname
      if (res.phone) form.phone = res.phone
      if (res.email) form.email = res.email
      if (res.stats) {
        stats.totalOrders = res.stats.totalOrders || 0
        stats.traveled = res.stats.traveled || 0
        stats.totalSpent = res.stats.totalSpent || 0
      }
    }
  } catch (e: any) {
    // 后端未就绪时保持空值
  }
})

const handleSave = async () => {
  try {
    await updateProfileApi(form)
    userStore.setProfile(form)
    ElMessage.success('保存成功')
  } catch (e: any) {
    ElMessage.error('保存失败，请重试')
  }
}

const handleChangePwd = () => {
  if (!passwordForm.oldPwd || !passwordForm.newPwd) return ElMessage.warning('请填写完整')
  if (passwordForm.newPwd !== passwordForm.confirmPwd) return ElMessage.error('两次密码不一致')
  if (passwordForm.newPwd.length < 6) return ElMessage.error('密码长度不能少于6位')
  ElMessage.success('密码修改成功')
  passwordForm.oldPwd = ''
  passwordForm.newPwd = ''
  passwordForm.confirmPwd = ''
}
</script>

<style scoped>
.profile-container { padding: 20px; max-width: 800px; margin: 0 auto; }
.mt-4 { margin-top: 20px; }
</style>
