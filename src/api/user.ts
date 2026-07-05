import request from '@/utils/request'
export const loginApi = (data: any) => request.post('/auth/login', data)

// 获取个人信息
export const getProfileApi = () => request.get('/user/profile')

// 修改个人信息
export const updateProfileApi = (data: { nickname?: string; phone?: string; email?: string }) =>
  request.put('/user/profile', data)
