import axios from 'axios'

export const api = axios.create({
  baseURL: 'http://localhost:8080',
  withCredentials: true,
})

let accessToken: string | null = null

declare module 'axios' {
  export interface AxiosRequestConfig { _emsRetried?: boolean }
}

export function setAccessToken(token: string | null) {
  accessToken = token
}

api.interceptors.request.use(config => {
  const url = String(config.url ?? '')
  const publicAuthRequest = ['/auth/login', '/auth/refresh', '/auth/forgot-password', '/auth/reset-password', '/auth/verify-email', '/auth/verification/request'].some(path => url.includes(path))
  if (accessToken && !publicAuthRequest) config.headers.Authorization = `Bearer ${accessToken}`
  else delete config.headers.Authorization
  return config
})

api.interceptors.response.use(response => response, async error => {
  const config = error.config
  const url = String(config?.url ?? '')
  if (error.response?.status === 401 && config && !config._emsRetried
      && !['/auth/login', '/auth/refresh', '/auth/forgot-password', '/auth/reset-password', '/auth/verify-email', '/auth/verification/request'].some(path => url.includes(path))) {
    config._emsRetried = true
    try {
      const refreshed = await api.post<{ accessToken: string; user: unknown }>('/auth/refresh', {})
      setAccessToken(refreshed.data.accessToken)
      window.dispatchEvent(new CustomEvent('ems:session-restored', { detail: refreshed.data.user }))
      config.headers.Authorization = `Bearer ${refreshed.data.accessToken}`
      return api(config)
    } catch {
      setAccessToken(null)
      window.dispatchEvent(new Event('ems:unauthorized'))
    }
  }
  return Promise.reject(error)
})
