import request from '@/utils/request'

// 获取常用乘车人列表
export const getPassengersApi = () => request.get('/passengers')

// 添加常用乘车人
export const addPassengerApi = (data: { name: string; idCard: string; phone: string }) =>
  request.post('/passengers', data)

// 删除常用乘车人
export const deletePassengerApi = (id: number) => request.delete(`/passengers/${id}`)
