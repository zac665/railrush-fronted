import request from '@/utils/request'

// 获取订单详情
export const getOrderDetailApi = (orderId: string) => request.get(`/orders/${orderId}`)

// 申请退票
export const refundOrderApi = (orderId: string) => request.post(`/orders/${orderId}/refund`)
