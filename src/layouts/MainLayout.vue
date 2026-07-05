<template>
  <el-container class="app-container">
    <el-header class="header">
      <div class="logo" @click="$router.push('/')">🚄 RailRush</div>
      <el-menu mode="horizontal" :ellipsis="false" router>
        <el-menu-item index="/">首页</el-menu-item>
        <el-menu-item index="/user/orders">我的订单</el-menu-item>
        <el-menu-item index="/user/passengers">常用乘车人</el-menu-item>
        <el-menu-item index="/user/profile">个人中心</el-menu-item>
        <el-menu-item v-if="userStore.isAdmin()" index="/admin/stock">库存管理</el-menu-item>
      </el-menu>
      <div class="user-actions">
        <el-button type="danger" text @click="handleLogout">退出登录</el-button>
      </div>
    </el-header>
    <el-main class="main-content">
      <router-view />
    </el-main>
    <Footer />
  </el-container>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/users'
import Footer from '@/components/Footer.vue'

const router = useRouter()
const userStore = useUserStore()

const handleLogout = () => {
  userStore.logout()
  router.push('/login')
}
</script>

<style scoped>
.app-container { min-height: 100vh; display: flex; flex-direction: column; }
.header { display: flex; align-items: center; background: #fff; border-bottom: 1px solid #eee; padding: 0 20px; position: sticky; top: 0; z-index: 100; }
.logo { font-size: 24px; font-weight: bold; color: #409eff; margin-right: 40px; cursor: pointer; white-space: nowrap; }
.main-content { flex: 1; }
.user-actions { margin-left: auto; }
</style>
