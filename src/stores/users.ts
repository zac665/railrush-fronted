import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const username = ref(localStorage.getItem('username') || '')
  const phone = ref(localStorage.getItem('phone') || '')
  const email = ref(localStorage.getItem('email') || '')
  const role = ref(localStorage.getItem('role'))

  const setToken = (t: string) => {
    token.value = t
    localStorage.setItem('token', t)
  }

  const setProfile = (data: { nickname?: string; phone?: string; email?: string; role?: string }) => {
    if (data.nickname) { username.value = data.nickname; localStorage.setItem('username', data.nickname) }
    if (data.phone) { phone.value = data.phone; localStorage.setItem('phone', data.phone) }
    if (data.email) { email.value = data.email; localStorage.setItem('email', data.email) }
    if (data.role) { role.value = data.role; localStorage.setItem('role', data.role) }
  }

  const isAdmin = () => role.value === 'admin'

  const logout = () => {
    token.value = ''
    username.value = ''
    phone.value = ''
    email.value = ''
    role.value = ''
    localStorage.removeItem('token')
    localStorage.removeItem('username')
    localStorage.removeItem('phone')
    localStorage.removeItem('email')
    localStorage.removeItem('role')
  }

  return { token, username, phone, email, role, setToken, setProfile, isAdmin, logout }
})
