import request from '@/utils/request'

/** GET /oa/message/my  未读在前 */
export function listMyMessage() {
  return request.get('/oa/message/my')
}

/** PUT /oa/message/read  body: string[] id 列表 */
export function markMessageRead(ids) {
  return request.put('/oa/message/read', ids)
}
