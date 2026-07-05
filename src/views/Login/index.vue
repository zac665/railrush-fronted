<template>
  <div class="login-container">
    <el-card class="login-card">
      <h2>RailRush 抢票系统登录</h2>
      <el-form :model="form" label-width="80">
        <el-form-item label="手机号">
          <el-input v-model="form.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.code" placeholder="请输入密码:1234" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="isLogging" @click="handleLogin" style="width: 100%">登录</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { loginApi } from '@/api/user'
import { useUserStore } from '@/stores/users'
import { ElMessage } from 'element-plus'

const router = useRouter()
const userStore = useUserStore()
const form = reactive({ phone: '', code: '' })
const isLogging = ref(false)

const handleLogin = async () => {
  if (!form.phone || !form.code) return ElMessage.warning('请填写手机号和验证码')
  isLogging.value = true
  try {
    const res: any = await loginApi(form)
    userStore.setToken(res.token)
    userStore.setProfile({ nickname: res.nickname, phone: res.phone, email: res.email, role: res.role })
    ElMessage.success('登录成功')
    router.push('/')
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '登录失败，请检查账号密码')
  } finally {
    isLogging.value = false
  }
}
</script>

<style scoped>
.login-container { height: 100vh; display: flex; justify-content: center; align-items: center; background: #f0f2f5; }
.login-card { width: 400px; }
</style>
