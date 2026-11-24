import axios from 'axios'
import request from '@/utils/request'

/** POST /public/link/create */
export function createPublicLink(data) {
  return request.post('/public/link/create', data)
}

/** GET /public/link/list */
export function listPublicLink() {
  return request.get('/public/link/list')
}

/** POST /public/link/disable */
export function disablePublicLink(data) {
  return request.post('/public/link/disable', data)
}

/**
 * 匿名打开下载：独立 axios，不带 Token，也不走业务 401 跳登录。
 * 成功返回 blob Response；失败抛 Error(message)
 */
export async function openPublicLink(token) {
  const base = import.meta.env.VITE_APP_BASE_API || ''
  const res = await axios.get(`${base}/public/link/open`, {
    params: { token },
    responseType: 'blob',
    timeout: 60000,
    validateStatus: () => true,
  })
  const ct = res.headers['content-type'] || ''
  if (ct.includes('application/json') || (res.data && res.data.type === 'application/json')) {
    const text = await res.data.text()
    let message = '链接无效'
    try {
      const json = JSON.parse(text)
      message = json.message || message
    } catch {
      // ignore
    }
    throw new Error(message)
  }
  if (res.status !== 200) {
    throw new Error('链接无效')
  }
  return res
}
