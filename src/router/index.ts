import { createRouter, createWebHistory } from 'vue-router'
import MainLayout from '@/layouts/MainLayout.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: MainLayout,
      children: [
        { path: '', name: 'Home', component: () => import('@/views/Home/index.vue') },
        { path: 'search', name: 'SearchList', component: () => import('@/views/SearchList/index.vue') },
        { path: 'order/confirm', name: 'OrderConfirm', component: () => import('@/views/OrderConfirm/index.vue') },
        { path: 'order/result/:orderId', name: 'OrderResult', component: () => import('@/views/OrderResult/index.vue') },
        { path: 'order/detail/:orderId', name: 'OrderDetail', component: () => import('@/views/OrderDetail/index.vue') },
        { path: 'user/orders', name: 'UserOrders', component: () => import('@/views/User/Orders.vue') },
        { path: 'user/profile', name: 'UserProfile', component: () => import('@/views/User/Profile.vue') },
        { path: 'user/passengers', name: 'Passengers', component: () => import('@/views/User/Passengers.vue') },
        { path: 'refund/:orderId', name: 'Refund', component: () => import('@/views/Refund/index.vue') },
        { path: 'admin/stock', name: 'StockManage', component: () => import('@/views/Admin/StockManage.vue') },
      ]
    },
    { path: '/login', name: 'Login', component: () => import('@/views/Login/index.vue') }
  ]
})

// 路由守卫（开发阶段临时关闭）
// router.beforeEach((to, from, next) => {
//   const token = localStorage.getItem('token')
//   if (to.name === 'Login') {
//     if (token) next({ name: 'Home' })
//     else next()
//   } else if (!token) {
//     next({ name: 'Login' })
//   } else {
//     next()
//   }
// })

export default router
