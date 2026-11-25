import request from '@/utils/request'

/** GET /oa/message/my  未读在前 */
export function listMyMessage() {
  return request.get('/oa/message/my')
}

/** PUT /oa/message/read  body: string[] id 列表 */
export function markMessageRead(ids) {
  return request.put('/oa/message/read', ids)
}

/** GET /oa/message/onlineCount  WebSocket 连接数（非 Redis 在线用户） */
export function getOnlineCount() {
  return request.get('/oa/message/onlineCount')
}

/** POST /oa/message/pushTest  管理员给自己推测试消息 */
export function pushTestMessage() {
  return request.post('/oa/message/pushTest')
}
