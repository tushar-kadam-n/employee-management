import axios from 'axios'

export const api = axios.create({
  baseURL: 'http://localhost:8080',
})

let accessToken: string | null = null

export function setAccessToken(token: string | null) {
  accessToken = token
}

api.interceptors.request.use(config => {
  if (accessToken) config.headers.Authorization = `Bearer ${accessToken}`
  else delete config.headers.Authorization
  return config
})

api.interceptors.response.use(response => response, error => {
  if (error.response?.status === 401 && !String(error.config?.url ?? '').includes('/auth/login')) {
    setAccessToken(null)
    window.dispatchEvent(new Event('ems:unauthorized'))
  }
  return Promise.reject(error)
})
