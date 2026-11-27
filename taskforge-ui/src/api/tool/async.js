import request from '@/utils/request'

/** GET /tool/async/list → R<Page<MessageOutbox>> */
export function listAsync(params) {
  return request.get('/tool/async/list', { params })
}

/** PUT /tool/async/retry/{id} → R<Void> */
export function retryAsync(id) {
  return request.put(`/tool/async/retry/${id}`)
}
