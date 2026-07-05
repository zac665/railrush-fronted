import request from '@/utils/request'
export const getConfirmInfoApi = (params: any) => request.get('/orders/confirm', { params })
export const submitOrderApi = (data: any, token: string) => request.post('/orders/submit', data, { headers: { 'X-Request-Token': token } })
export const queryStatusApi = (orderId: string) => request.get(`/orders/${orderId}/status`)
export const payOrderApi = (orderNo: string) => request.post(`/pay/${orderNo}`, { payType: 1, amount: 0 })
export const getMyOrdersApi = () => request.get('/orders')
