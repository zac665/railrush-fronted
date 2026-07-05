import request from '@/utils/request'
export const getStationsApi = () => request.get('/base/stations')
export const getTrainListApi = (params: any) => request.get('/tickets/search', { params })

// 库存管理接口
export const getStockListApi = (params?: any) => request.get('/admin/stock', { params })
export const addStockApi = (data: any) => request.post('/admin/stock', data)
export const updateStockApi = (id: number, data: any) => request.put(`/admin/stock/${id}`, data)
export const deleteStockApi = (id: number) => request.delete(`/admin/stock/${id}`)
